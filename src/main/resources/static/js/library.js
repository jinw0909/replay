const libraryText = window.libraryMessages;

const uploadButton = document.getElementById('upload-button');
const firstUploadButton = document.getElementById('first-upload-button');
const videoInput = document.getElementById('video-input');
const uploadQueue = document.getElementById('upload-queue');
const uploadItems = document.getElementById('upload-items');

const videoGrid = document.getElementById('video-grid');
const emptyState = document.getElementById('empty-state');
const loadMoreButton = document.getElementById('load-more-button');
const libraryMessage = document.getElementById('library-message');

const filterAll = document.getElementById('filter-all');
const filterUnsorted = document.getElementById('filter-unsorted');
const filterFavorites = document.getElementById('filter-favorites');
const filterCategory = document.getElementById('filter-category');

const filterSubcategory =
    document.getElementById('filter-subcategory');

const selectionModeButton =
    document.getElementById('selection-mode-button');

const selectionCount =
    document.getElementById('selection-count');

const selectionMessage =
    document.getElementById('selection-message');

const bulkShareButton =
    document.getElementById('bulk-share-button');

const bulkSharingDialog =
    document.getElementById('bulk-sharing-dialog');

const bulkSharingForm =
    document.getElementById('bulk-sharing-form');

const bulkSharingCount =
    document.getElementById('bulk-sharing-count');

const bulkSharingFields =
    document.getElementById('bulk-sharing-fields');

const bulkSharingTargetList =
    document.getElementById('bulk-sharing-target-list');

const bulkSharingMessage =
    document.getElementById('bulk-sharing-message');

const bulkSharingCancel =
    document.getElementById('bulk-sharing-cancel');

const bulkSharingSubmit =
    document.getElementById('bulk-sharing-submit');

let bulkSharingBusy = false;

let bulkSharingVideoIds = [];


const MAX_SELECTED_VIDEOS = 100;

let selectionMode = false;

const selectedVideoIds = new Set();

let libraryCategories = [];

const PAGE_SIZE = 20;
const MAX_FILE_SIZE = 500 * 1024 * 1024;

let nextPage = 0;
let uploading = false;
let loading = false;
let listRequestId = 0;
const libraryParams = new URLSearchParams(
    window.location.search
);

let selectedCategory =
    libraryParams.get('unsorted') === 'true'
        ? 'UNSORTED'
        : libraryParams.get('category') || '';

let favoritesOnly =
    libraryParams.get('favorite') === 'true';


function openVideoDetail(id) {

    const navigation = {
        token: crypto.randomUUID(),
        selectedCategory,
        favoritesOnly,
        visitedIds: [String(id)],
        loadedPages: Math.max(nextPage, 1),
        scrollY: window.scrollY
    };

    sessionStorage.setItem(
        'replay.videoNavigation',
        JSON.stringify(navigation)
    );

    const params = new URLSearchParams();

    if (selectedCategory === 'UNSORTED') {

        params.set('unsorted', 'true');

    } else if (selectedCategory) {

        params.set('category', selectedCategory);
    }

    if (favoritesOnly) {

        params.set('favorite', 'true');
    }
    params.set('returnNav', navigation.token);
    const query = params.toString();

    // 브라우저의 뒤로가기를 사용할 때도 필터 유지
    history.replaceState(
        history.state,
        '',
        query ? `/?${query}` : '/'
    );

    window.location.assign(
        `/videos/${id}?nav=${navigation.token}`
    );
}


async function initializeLibraryVideos() {

    const returnToken =
        libraryParams.get('returnNav');

    let saved = null;

    if (returnToken) {

        try {

            const stored = JSON.parse(
                sessionStorage.getItem(
                    'replay.videoNavigation'
                )
            );

            if (stored
                && stored.token === returnToken
                && stored.selectedCategory === selectedCategory
                && stored.favoritesOnly === favoritesOnly) {

                saved = stored;
            }

        } catch (error) {

            console.warn(error);
        }

        const url = new URL(window.location.href);

        url.searchParams.delete('returnNav');

        history.replaceState(
            history.state,
            '',
            url
        );
    }

    if (saved) {

        history.scrollRestoration = 'manual';
    }

    let expectedRequestId = listRequestId + 1;

    await loadVideos(true);

    if (!saved) return;

    // 복원 도중 필터를 변경한 경우 중단
    if (listRequestId !== expectedRequestId) return;

    while (nextPage < saved.loadedPages
    && !loadMoreButton.hidden) {

        const previousPage = nextPage;

        expectedRequestId = listRequestId + 1;

        await loadVideos();

        if (listRequestId !== expectedRequestId
            || nextPage === previousPage) {

            return;
        }
    }

    requestAnimationFrame(() => {

        if (listRequestId === expectedRequestId) {

            window.scrollTo(0, saved.scrollY || 0);
        }
    });
}

/* =========================================================
   Video metadata
   ========================================================= */

async function calculateSha256(file) {

    const buffer = await file.arrayBuffer();

    const hash = await crypto.subtle.digest(
        'SHA-256',
        buffer
    );

    return Array.from(new Uint8Array(hash))
        .map(value => value.toString(16).padStart(2, '0'))
        .join('');
}

function getContentType(file) {

    const extension = file.name
        .split('.')
        .pop()
        .toLowerCase();

    const types = {
        mp4: 'video/mp4',
        mov: 'video/quicktime',
        webm: 'video/webm'
    };

    return types[extension] || null;
}

async function findVideoBox(file, type, start, end) {

    let offset = start;

    for (let i = 0; i < 4096 && offset + 8 <= end; i++) {

        const buffer = await file.slice(
            offset,
            Math.min(offset + 16, end)
        ).arrayBuffer();

        const view = new DataView(buffer);

        let size = view.getUint32(0);

        const boxType = String.fromCharCode(
            ...new Uint8Array(buffer, 4, 4)
        );

        let headerSize = 8;

        if (size === 1) {

            if (buffer.byteLength < 16) return null;

            size = Number(view.getBigUint64(8));
            headerSize = 16;

        } else if (size === 0) {

            size = end - offset;
        }

        if (!Number.isSafeInteger(size)
            || size < headerSize
            || size > end - offset) {

            return null;
        }

        if (boxType === type) {

            return {
                start: offset + headerSize,
                end: offset + size
            };
        }

        offset += size;
    }

    return null;
}

async function getCapturedAt(file) {

    if (!/\.(mp4|mov)$/i.test(file.name)) {
        return null;
    }

    try {

        const moov = await findVideoBox(
            file, 'moov', 0, file.size
        );

        if (!moov) return null;

        const mvhd = await findVideoBox(
            file, 'mvhd', moov.start, moov.end
        );

        if (!mvhd) return null;

        const buffer = await file.slice(
            mvhd.start,
            Math.min(mvhd.start + 12, mvhd.end)
        ).arrayBuffer();

        const view = new DataView(buffer);

        if (view.byteLength < 8) return null;

        const version = view.getUint8(0);

        let seconds;

        if (version === 0) {

            seconds = view.getUint32(4);

        } else if (version === 1
            && view.byteLength >= 12) {

            seconds = Number(view.getBigUint64(4));

        } else {

            return null;
        }

        const timestamp =
            (seconds - 2082844800) * 1000;

        // 비정상적인 날짜 제외
        if (!Number.isFinite(timestamp)
            || timestamp < 0
            || timestamp > Date.now() + 86400000) {

            return null;
        }

        return formatLocalDateTime(
            new Date(timestamp)
        );

    } catch (error) {

        console.warn(
            'Failed to extract captured date',
            error
        );

        return null;
    }
}

function formatLocalDateTime(date) {

    const pad = value =>
        String(value).padStart(2, '0');

    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
        + `T${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

function getVideoDuration(file) {

    return new Promise(resolve => {

        const video = document.createElement('video');
        const url = URL.createObjectURL(file);

        let finished = false;

        function finish(duration) {

            if (finished) return;

            finished = true;

            clearTimeout(timer);

            video.removeAttribute('src');
            video.load();

            URL.revokeObjectURL(url);

            resolve(duration);
        }

        const timer = setTimeout(() => finish(null), 10000);

        video.preload = 'metadata';

        video.onloadedmetadata = () => {

            const duration = Math.round(video.duration * 1000);

            finish(
                Number.isFinite(duration) && duration > 0
                    ? duration
                    : null
            );
        };

        video.onerror = () => finish(null);

        video.src = url;
    });
}

function generateThumbnail(file) {

    return new Promise(resolve => {

        const video = document.createElement('video');
        const url = URL.createObjectURL(file);

        let finished = false;
        let capturing = false;

        function finish(blob) {

            if (finished) return;

            finished = true;

            clearTimeout(timer);

            video.onloadedmetadata = null;
            video.onseeked = null;
            video.onerror = null;

            video.removeAttribute('src');
            video.load();

            URL.revokeObjectURL(url);

            resolve(blob);
        }

        const timer = setTimeout(
            () => finish(null),
            15000
        );

        video.preload = 'auto';
        video.muted = true;
        video.playsInline = true;

        video.onloadedmetadata = () => {

            if (!Number.isFinite(video.duration)
                || video.duration <= 0) {

                finish(null);
                return;
            }

            // Capture at 25% of the video.
            video.currentTime = video.duration * 0.25;
        };

        video.onseeked = () => {

            if (finished || capturing) return;

            capturing = true;

            try {

                const width = video.videoWidth;
                const height = video.videoHeight;

                if (!width || !height) {
                    finish(null);
                    return;
                }

                const scale = Math.min(
                    1,
                    480 / Math.max(width, height)
                );

                const canvas = document.createElement('canvas');

                canvas.width = Math.max(
                    1,
                    Math.round(width * scale)
                );

                canvas.height = Math.max(
                    1,
                    Math.round(height * scale)
                );

                const context = canvas.getContext('2d');

                context.drawImage(
                    video,
                    0,
                    0,
                    canvas.width,
                    canvas.height
                );

                canvas.toBlob(
                    blob => finish(blob),
                    'image/jpeg',
                    0.8
                );

            } catch (error) {
                finish(null);
            }
        };

        video.onerror = () => finish(null);

        video.src = url;
    });
}

async function uploadThumbnail(videoId, blob) {

    if (!blob) return;

    const formData = new FormData();

    formData.append(
        'file',
        blob,
        'thumbnail.jpg'
    );

    await api(`/api/videos/${videoId}/thumbnail`, {
        method: 'POST',
        body: formData
    });
}

/* =========================================================
   Direct S3 upload
   ========================================================= */

function uploadToS3(file, uploadUrl, headers, onProgress) {

    return new Promise((resolve, reject) => {

        const xhr = new XMLHttpRequest();

        xhr.open('PUT', uploadUrl);

        xhr.timeout = 15 * 60 * 1000;

        for (const [name, values] of Object.entries(headers)) {
            xhr.setRequestHeader(name, values.join(', '));
        }

        xhr.upload.onprogress = event => {

            if (event.lengthComputable) {

                const percent = Math.round(
                    event.loaded / event.total * 100
                );

                onProgress(percent);
            }
        };

        xhr.onload = () => {

            // 412: the same pending object may already exist.
            if ((xhr.status >= 200 && xhr.status < 300)
                || xhr.status === 412) {

                resolve();

            } else {

                reject(new Error(`${libraryText.s3Failed} (${xhr.status})`));
            }
        };

        xhr.onerror = () => {
            reject(new Error(libraryText.networkError));
        };

        xhr.ontimeout = () => {
            reject(new Error(libraryText.timeout));
        };

        xhr.send(file);
    });
}


/* =========================================================
   Upload queue
   ========================================================= */

function createUploadItem(file) {

    const item = document.createElement('div');
    item.className = 'upload-item';

    const name = document.createElement('div');
    name.className = 'upload-name';
    name.textContent = file.name;

    const status = document.createElement('div');
    status.className = 'upload-status';
    status.textContent = libraryText.waiting;

    const progress = document.createElement('progress');
    progress.max = 100;
    progress.value = 0;

    const retry = document.createElement('button');
    retry.className = 'retry-button';
    retry.textContent = libraryText.retry;
    retry.type = 'button';
    retry.hidden = true;

    item.append(name, status, progress, retry);
    uploadItems.append(item);

    return {
        item,
        file,
        status,
        progress,
        retry
    };
}

function removeUploadItem(job, delay = 0) {

    setTimeout(() => {

        job.item.remove();
        job.file = null;

        if (uploadItems.childElementCount === 0) {
            uploadQueue.hidden = true;
        }

    }, delay);
}

async function uploadVideo(job) {

    const file = job.file;

    job.retry.hidden = true;
    job.progress.value = 0;
    job.item.classList.remove('failed', 'completed');

    try {

        const contentType = getContentType(file);

        if (!contentType) {
            throw new Error(libraryText.unsupportedFormat);
        }

        if (file.size <= 0 || file.size > MAX_FILE_SIZE) {
            throw new Error(libraryText.invalidSize);
        }

        job.status.textContent = libraryText.checking;

        const sha256 = await calculateSha256(file);
        const durationMs = await getVideoDuration(file);
        const capturedAt = await getCapturedAt(file);

        const init = await api('/api/videos/upload/init', {
            method: 'POST',
            body: JSON.stringify({
                originalFilename: file.name,
                contentType,
                sizeBytes: file.size,
                sha256
            })
        });

        job.status.textContent = libraryText.uploading;

        await uploadToS3(
            file,
            init.uploadUrl,
            init.headers,
            percent => {
                job.progress.value = percent;
                job.status.textContent = `${libraryText.uploading} ${percent}%`;
            }
        );

        job.status.textContent = libraryText.verifying;

        await api(
            `/api/videos/${init.videoId}/upload/complete`,
            {
                method: 'POST',
                body: JSON.stringify({
                    durationMs,
                    capturedAt
                })
            }
        );

        job.status.textContent = libraryText.thumbnail;

        try {

            const thumbnail = await generateThumbnail(file);

            if (thumbnail) {
                await uploadThumbnail(
                    init.videoId,
                    thumbnail
                );
            }

        } catch (error) {

            console.warn('Thumbnail generation failed', error);
        }

        job.progress.value = 100;
        job.status.textContent = libraryText.completed;
        job.item.classList.add('completed');

        job.file = null;

        removeUploadItem(job, 3000);

    } catch (error) {

        if (error.status === 409 && !error.code) {

            job.status.textContent = libraryText.conflict;

        } else {

            job.status.textContent = error.message;
        }

        job.item.classList.add('failed');
        job.retry.hidden = false;
    }
}

function setUploading(value) {

    uploading = value;

    uploadButton.disabled = value;
    firstUploadButton.disabled = value;
    videoInput.disabled = value;

    document.querySelectorAll('.retry-button')
        .forEach(button => button.disabled = value);

    const languageSelector =
        document.getElementById('language-select');

    if (languageSelector) {
        languageSelector.disabled = value;
    }
}

async function processUploads(jobs) {

    if (uploading) return;

    setUploading(true);

    try {

        // Process one video at a time.
        for (const job of jobs) {
            await uploadVideo(job);
        }

        await loadVideos(true);

    } finally {

        setUploading(false);
    }
}

uploadButton.onclick = () => videoInput.click();
firstUploadButton.onclick = () => videoInput.click();

videoInput.addEventListener('change', async () => {

    const files = Array.from(videoInput.files);

    videoInput.value = '';

    if (!files.length || uploading) return;

    uploadQueue.hidden = false;

    const jobs = files.map(createUploadItem);

    jobs.forEach(job => {

        job.retry.onclick = () => {
            processUploads([job]);
        };
    });

    await processUploads(jobs);
});


/* =========================================================
   Video library
   ========================================================= */

async function initializeCategoryOptions() {

    filterCategory.disabled = true;

    try {

        libraryCategories =
            (await api('/api/categories')).filter(
                category => category.active !== false
            );

        filterCategory.replaceChildren(
            new Option(libraryText.allCategories, ''),
            new Option(libraryText.unsorted, 'UNSORTED')
        );

        const roots = libraryCategories.filter(
            category => category.parentId === null
        );

        for (const root of roots) {

            filterCategory.add(
                new Option(root.name, root.code)
            );
        }

        filterCategory.disabled = false;

        updateFilterUI();

    } catch (error) {

        filterCategory.replaceChildren(
            new Option(libraryText.categoriesUnavailable, '')
        );

        console.error(
            'Unable to load categories',
            error
        );
    }
}

function updateCategoryFilterOptions() {

    filterSubcategory.replaceChildren(
        new Option(libraryText.selectSubcategory, '')
    );

    filterSubcategory.disabled = true;

    const selected = libraryCategories.find(
        category => category.code === selectedCategory
    );

    if (!selected) {

        filterCategory.value = selectedCategory;

        return;
    }

    const root = selected.parentId === null
        ? selected
        : libraryCategories.find(
            category => category.id === selected.parentId
        );

    if (!root) return;

    filterCategory.value = root.code;

    const children = libraryCategories.filter(
        category => category.parentId === root.id
    );

    if (children.length === 0) {

        filterSubcategory.replaceChildren(
            new Option(libraryText.noSubcategories, '')
        );

        return;
    }

    filterSubcategory.replaceChildren(
        new Option(libraryText.allCategoryPattern.replace('%s', root.name), root.code)
    );

    for (const child of children) {

        filterSubcategory.add(
            new Option(child.name, child.code)
        );
    }

    filterSubcategory.disabled = false;

    filterSubcategory.value = selectedCategory;
}

function setFilterActive(button, active) {

    button.classList.toggle('active', active);

    button.setAttribute(
        'aria-pressed',
        String(active)
    );
}

function updateFilterUI() {

    setFilterActive(
        filterAll,
        !selectedCategory && !favoritesOnly
    );

    setFilterActive(
        filterUnsorted,
        selectedCategory === 'UNSORTED'
    );

    setFilterActive(
        filterFavorites,
        favoritesOnly
    );

    updateCategoryFilterOptions();
}

function applyFilters() {

    const url = new URL(window.location.href);

    url.searchParams.delete('category');
    url.searchParams.delete('unsorted');
    url.searchParams.delete('favorite');

    if (selectedCategory === 'UNSORTED') {

        url.searchParams.set('unsorted', 'true');

    } else if (selectedCategory) {

        url.searchParams.set('category', selectedCategory);
    }

    if (favoritesOnly) {

        url.searchParams.set('favorite', 'true');
    }

    history.replaceState(history.state, '', url);

    updateFilterUI();

    loadVideos(true);
}

filterAll.onclick = () => {

    selectedCategory = '';
    favoritesOnly = false;

    applyFilters();
};

filterUnsorted.onclick = () => {

    selectedCategory =
        selectedCategory === 'UNSORTED'
            ? ''
            : 'UNSORTED';

    applyFilters();
};

filterFavorites.onclick = () => {

    favoritesOnly = !favoritesOnly;

    applyFilters();
};

filterCategory.onchange = () => {

    selectedCategory = filterCategory.value;

    applyFilters();
};


filterSubcategory.onchange = () => {

    selectedCategory = filterSubcategory.value;

    applyFilters();
};

function formatDuration(durationMs) {

    if (!durationMs) return '--:--';

    const seconds = Math.floor(durationMs / 1000);

    const minutes = Math.floor(seconds / 60);
    const remainder = seconds % 60;

    return `${minutes}:${String(remainder).padStart(2, '0')}`;
}

/* =========================================================
   Video selection
   ========================================================= */

function updateVideoCardSelection(card) {

    const selected =
        selectedVideoIds.has(card.dataset.videoId);

    card.classList.toggle(
        'is-selected',
        selectionMode && selected
    );

    if (selectionMode) {

        card.setAttribute(
            'aria-pressed',
            String(selected)
        );

    } else {

        card.removeAttribute('aria-pressed');
    }
}

function updateSelectionUI() {

    videoGrid.classList.toggle(
        'selection-mode',
        selectionMode
    );

    selectionModeButton.textContent = selectionMode
        ? libraryText.selectionCancel
        : libraryText.selectionStart;

    selectionModeButton.setAttribute(
        'aria-pressed',
        String(selectionMode)
    );

    selectionModeButton.classList.toggle(
        'active',
        selectionMode
    );

    selectionCount.hidden = !selectionMode;

    selectionCount.textContent =
        `${libraryText.selectionCount}: ${selectedVideoIds.size}`;

    videoGrid.querySelectorAll('.video-card')
        .forEach(updateVideoCardSelection);

    bulkShareButton.hidden = !selectionMode;

    bulkShareButton.disabled =
        selectedVideoIds.size === 0
        || bulkSharingBusy;
}

function setSelectionMode(value) {

    selectionMode = value;

    if (!selectionMode) {
        selectedVideoIds.clear();
    }

    selectionMessage.hidden = true;

    updateSelectionUI();
}

function toggleVideoSelection(videoId) {

    const id = String(videoId);

    if (selectedVideoIds.has(id)) {

        selectedVideoIds.delete(id);

    } else {

        if (selectedVideoIds.size >= MAX_SELECTED_VIDEOS) {

            selectionMessage.textContent =
                libraryText.selectionLimit;

            selectionMessage.hidden = false;

            return;
        }

        selectedVideoIds.add(id);
    }

    selectionMessage.hidden = true;

    updateSelectionUI();
}

/* =========================================================
   Bulk video sharing
   ========================================================= */

function setBulkSharingBusy(value) {

    bulkSharingBusy = value;

    bulkSharingFields.disabled = value;
    bulkSharingSubmit.disabled = value;
    bulkSharingCancel.disabled = value;

    updateSelectionUI();
}

function renderBulkSharingTargets(connections) {

    bulkSharingTargetList.replaceChildren();

    const targets = [
        connections.coach,
        ...(connections.observers || [])
    ].filter(Boolean);

    if (targets.length === 0) {

        const empty = document.createElement('p');

        empty.textContent =
            libraryText.noSharingConnections;

        bulkSharingTargetList.append(empty);

        return;
    }

    for (const connection of targets) {

        const label = document.createElement('label');

        label.className = 'sharing-target';

        const checkbox = document.createElement('input');

        checkbox.type = 'checkbox';
        checkbox.name = 'connectionId';
        checkbox.value = connection.connectionId;

        const info = document.createElement('span');

        const name = document.createElement('strong');

        name.textContent =
            connection.nickname || connection.username;

        const type = document.createElement('small');

        type.textContent = connection.type === 'COACH'
            ? libraryText.coach
            : libraryText.observer;

        info.append(name, type);

        label.append(checkbox, info);

        bulkSharingTargetList.append(label);
    }
}

async function openBulkSharingDialog() {

    if (selectedVideoIds.size === 0
        || bulkSharingBusy) {

        return;
    }

    bulkSharingVideoIds = Array
        .from(selectedVideoIds, Number);

    bulkSharingCount.textContent =
        `${libraryText.selectionCount}: ${bulkSharingVideoIds.length}`;

    bulkSharingTargetList.replaceChildren();

    bulkSharingMessage.textContent =
        libraryText.loading;

    bulkSharingDialog.showModal();

    setBulkSharingBusy(true);

    let loaded = false;

    try {

        const connections = await api(
            '/api/me/connections'
        );

        renderBulkSharingTargets(connections);

        bulkSharingMessage.textContent = '';

        loaded = true;

    } catch (error) {

        bulkSharingMessage.textContent = error.message;

    } finally {

        setBulkSharingBusy(false);

        bulkSharingSubmit.disabled =
            !loaded
            || !bulkSharingTargetList.querySelector(
                'input[type="checkbox"]'
            );
    }
}

async function submitBulkSharing(event) {

    event.preventDefault();

    if (bulkSharingBusy) return;

    const connectionIds = Array.from(
        bulkSharingTargetList.querySelectorAll(
            'input:checked'
        ),
        input => Number(input.value)
    );

    if (connectionIds.length === 0) {

        bulkSharingMessage.textContent =
            libraryText.selectSharingTarget;

        return;
    }

    if (connectionIds.length > 20) {

        bulkSharingMessage.textContent =
            libraryText.sharingTargetLimit;

        return;
    }

    setBulkSharingBusy(true);

    bulkSharingMessage.textContent =
        libraryText.sharingInProgress;

    try {

        const result = await api(
            '/api/videos/bulk-sharing',
            {
                method: 'POST',

                body: JSON.stringify({
                    videoIds: bulkSharingVideoIds,
                    connectionIds
                })
            }
        );

        bulkSharingDialog.close();

        setSelectionMode(false);

        selectionMessage.textContent = [
            libraryText.bulkSharingComplete,
            `${libraryText.addedGrantCount}: ${result.addedGrantCount}`,
            `${libraryText.skippedPublicCount}: ${result.skippedPublicCount}`
        ].join(' · ');

        selectionMessage.hidden = false;

    } catch (error) {

        bulkSharingMessage.textContent = error.message;

    } finally {

        setBulkSharingBusy(false);
    }
}

function renderVideo(video) {

    const card = document.createElement('button');
    card.className = 'video-card';
    card.type = 'button';

    const preview = document.createElement('div');
    preview.className = 'video-preview';

    const playIcon = document.createElement('span');
    playIcon.className = 'play-icon';
    playIcon.textContent = '▶';

    const duration = document.createElement('span');
    duration.className = 'video-duration';
    duration.textContent = formatDuration(video.durationMs);

    const selectionIndicator = document.createElement('span');

    selectionIndicator.className =
        'video-selection-indicator';

    selectionIndicator.textContent = '✓';

    selectionIndicator.setAttribute(
        'aria-hidden',
        'true'
    );

    preview.append(selectionIndicator);

    preview.append(playIcon, duration);

    if (video.favorite) {

        const favoriteBadge = document.createElement('span');

        favoriteBadge.className = 'video-favorite';
        favoriteBadge.textContent = '★';
        favoriteBadge.setAttribute('aria-label', libraryText.favorite);

        preview.append(favoriteBadge);
    }

    if (video.thumbnailUrl) {

        const image = document.createElement('img');

        image.className = 'video-thumbnail';
        image.alt = '';
        image.loading = 'lazy';
        image.decoding = 'async';

        image.onload = () => {
            preview.classList.add('has-thumbnail');
        };

        image.onerror = () => {
            image.remove();
        };

        preview.prepend(image);

        image.src = video.thumbnailUrl;
    }

    const title = document.createElement('div');

    title.className = 'video-card-title';
    title.textContent = video.title?.trim() || '';
    title.title = title.textContent;

    const categories = document.createElement('div');

    categories.className = 'video-categories';

    const videoCategories = video.categories || [];

    const maxVisibleCategories = 2;

    if (videoCategories.length === 0) {

        const tag = document.createElement('span');

        tag.className = 'video-category-tag unsorted';
        tag.textContent = libraryText.unsorted;

        categories.append(tag);

    } else {

        for (const category of videoCategories.slice(
            0, maxVisibleCategories
        )) {

            const tag = document.createElement('span');

            tag.className = 'video-category-tag';
            tag.textContent = category.name;
            tag.title = category.name;

            categories.append(tag);
        }

        const remaining =
            videoCategories.length - maxVisibleCategories;

        if (remaining > 0) {

            const tag = document.createElement('span');

            tag.className = 'video-category-tag more';
            tag.textContent = `+${remaining}`;

            tag.title = videoCategories
                .slice(maxVisibleCategories)
                .map(category => category.name)
                .join(' · ');

            categories.append(tag);
        }
    }

    card.append(preview);

    card.dataset.videoId = String(video.id);

    if (title.textContent) {
        card.append(title);
    }

    const meta = document.createElement('div');

    meta.className = 'video-meta';
    meta.textContent = formatVideoDateTime(video);

    card.append(meta, categories);

    card.onclick = () => {

        if (selectionMode) {

            toggleVideoSelection(video.id);

        } else {

            openVideoDetail(video.id);
        }
    };

    updateVideoCardSelection(card);

    videoGrid.append(card);
}

async function loadVideos(reset = false) {

    if (loading && !reset) return;

    loading = true;
    loadMoreButton.disabled = true;

    const requestId = ++listRequestId;
    const page = reset ? 0 : nextPage;

    if (reset) {

        nextPage = 0;

        videoGrid.replaceChildren();

        emptyState.hidden = true;
        loadMoreButton.hidden = true;

        selectedVideoIds.clear();

        selectionMessage.hidden = true;

        updateSelectionUI();
    }

    libraryMessage.textContent = libraryText.loading;

    const params = new URLSearchParams({
        page: String(page),
        size: String(PAGE_SIZE)
    });

    if (selectedCategory === 'UNSORTED') {

        params.set('unsorted', 'true');

    } else if (selectedCategory) {

        params.set('category', selectedCategory);
    }

    if (favoritesOnly) {
        params.set('favorite', 'true');
    }

    try {

        const result = await api(
            `/api/videos?${params.toString()}`
        );

        if (requestId !== listRequestId) return;

        result.items.forEach(renderVideo);

        nextPage = page + 1;

        const filtered =
            Boolean(selectedCategory) || favoritesOnly;

        emptyState.hidden = result.totalElements > 0;

        emptyState.querySelector('h2').textContent =
            filtered
                ? libraryText.noMatchingVideos
                : libraryText.noVideos;

        emptyState.querySelector('p').textContent =
            filtered
                ? libraryText.tryFilter
                : libraryText.emptyDescription;

        firstUploadButton.hidden = filtered;

        loadMoreButton.hidden = !result.hasNext;

        libraryMessage.textContent = '';

    } catch (error) {

        if (requestId === listRequestId) {
            libraryMessage.textContent = error.message;
        }

    } finally {

        if (requestId === listRequestId) {

            loading = false;
            loadMoreButton.disabled = false;
        }
    }
}

loadMoreButton.onclick = () => loadVideos();

window.addEventListener('pageshow', event => {

    if (event.persisted) {

        window.location.reload();
    }
});

selectionModeButton.onclick = () => {

    setSelectionMode(!selectionMode);
};

bulkShareButton.onclick = openBulkSharingDialog;

bulkSharingForm.onsubmit = submitBulkSharing;

bulkSharingCancel.onclick = () => {

    if (!bulkSharingBusy) {
        bulkSharingDialog.close();
    }
};

bulkSharingDialog.addEventListener('cancel', event => {

    if (bulkSharingBusy) {
        event.preventDefault();
    }
});

/* =========================================================
   Initialize
   ========================================================= */
initializeCategoryOptions();

updateFilterUI();

initializeLibraryVideos();