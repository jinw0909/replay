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


/* =========================================================
   Library view and calendar
   ========================================================= */

const calendarViewButton =
    document.getElementById('calendar-view-button');

const listViewButton =
    document.getElementById('list-view-button');

const calendarPanel =
    document.getElementById('library-calendar');

const calendarDateLabel =
    document.getElementById('calendar-selected-date');

const calendar = window.LibraryCalendar;

const VIEW_STORAGE_KEY = 'replay.library.view';

function getSavedView() {

    try {
        return localStorage.getItem(VIEW_STORAGE_KEY);
    } catch {
        return null;
    }
}

const requestedView =
    libraryParams.get('view');

let libraryView =
    requestedView === 'list' || requestedView === 'calendar'
        ? requestedView
        : getSavedView() === 'list'
            ? 'list'
            : 'calendar';

let calendarDateInitialized = false;
let viewRequestId = 0;

function getLibraryFilters() {

    const params = new URLSearchParams();

    if (selectedCategory === 'UNSORTED') {
        params.set('unsorted', 'true');
    } else if (selectedCategory) {
        params.set('category', selectedCategory);
    }

    if (favoritesOnly) {
        params.set('favorite', 'true');
    }

    return params;
}

function getSelectedLibraryDate() {

    return libraryView === 'calendar'
        ? calendar.getDate()
        : null;
}

function appendLibraryViewParams(params) {

    params.set('view', libraryView);

    if (libraryView === 'calendar') {
        params.set('date', calendar.getDate());
    } else {
        params.delete('date');
    }
}

function syncLibraryViewUrl() {

    const url = new URL(window.location.href);

    appendLibraryViewParams(url.searchParams);

    history.replaceState(history.state, '', url);
}

function updateLibraryViewUI() {

    const calendarMode = libraryView === 'calendar';

    calendarPanel.hidden = !calendarMode;
    calendarDateLabel.hidden = !calendarMode;

    setFilterActive(calendarViewButton, calendarMode);
    setFilterActive(listViewButton, !calendarMode);
}

async function initializeCalendarDate() {

    if (calendarDateInitialized) return;

    const requestedDate = libraryParams.get('date');

    if (calendar.setDate(requestedDate)) {
        calendarDateInitialized = true;
        return;
    }

    try {

        const result = await api(
            '/api/videos/calendar/latest'
        );

        if (result.date) {
            calendar.setDate(result.date);
        }

    } catch (error) {

        console.warn(
            'Failed to load latest library date',
            error
        );
    }

    calendarDateInitialized = true;
}

async function switchLibraryView(view) {

    if (uploading || view === libraryView) return;

    const requestId = ++viewRequestId;

    libraryView = view;

    // 이전 목록 조회가 화면을 덮어쓰지 않도록 무효화
    ++listRequestId;

    loading = false;
    videoGrid.replaceChildren();
    emptyState.hidden = true;
    loadMoreButton.hidden = true;

    setSelectionMode(false);
    updateLibraryViewUI();

    try {
        localStorage.setItem(VIEW_STORAGE_KEY, view);
    } catch (error) {
        console.warn(error);
    }

    if (view === 'calendar') {

        await initializeCalendarDate();

        if (requestId !== viewRequestId) return;

        calendar.refresh();
    }

    if (requestId !== viewRequestId) return;

    syncLibraryViewUrl();

    await loadVideos(true);
}

async function initializeLibraryView() {

    calendar.initialize({

        getFilters: getLibraryFilters,

        onDateChange: () => {

            if (libraryView !== 'calendar') return;

            syncLibraryViewUrl();
            loadVideos(true);
        }
    });

    calendarViewButton.onclick =
        () => switchLibraryView('calendar');

    listViewButton.onclick =
        () => switchLibraryView('list');

    updateLibraryViewUI();

    const requestId = ++viewRequestId;

    if (libraryView === 'calendar') {

        await initializeCalendarDate();

        if (requestId !== viewRequestId) return;

        calendar.refresh();
    }

    if (requestId !== viewRequestId) return;

    syncLibraryViewUrl();

    await initializeLibraryVideos();
}


function openVideoDetail(id) {

    const navigation = {
        token: crypto.randomUUID(),
        selectedCategory,
        favoritesOnly,
        libraryView,
        selectedDate: getSelectedLibraryDate(),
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
    appendLibraryViewParams(params);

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
                && stored.favoritesOnly === favoritesOnly
                && stored.libraryView === libraryView
                && (stored.selectedDate || null)
                    === getSelectedLibraryDate()) {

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
    calendarViewButton.disabled = value;
    listViewButton.disabled = value;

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

        if (libraryView === 'calendar') {
            calendar.refresh();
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

    if (libraryView === 'calendar') {
        calendar.refresh();
    }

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

        card.querySelector('.video-card-open').setAttribute(
            'aria-pressed',
            String(selected)
        );

    } else {

        card.querySelector('.video-card-open').removeAttribute('aria-pressed');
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

function renderVideo(video, target = videoGrid) {

    const card = createVideoCard(
        video,
        libraryText
    );

    const preview = card.querySelector('.video-preview');

    const selectionIndicator =
        document.createElement('span');

    selectionIndicator.className =
        'video-selection-indicator';

    selectionIndicator.textContent = '✓';

    selectionIndicator.setAttribute(
        'aria-hidden',
        'true'
    );

    preview.append(selectionIndicator);

    card.querySelector('.video-card-open').onclick = () => {

        if (listRefreshing) return;

        if (selectionMode) {

            toggleVideoSelection(video.id);

        } else {

            openVideoDetail(video.id);
        }
    };

    updateVideoCardSelection(card);

    target.append(card);
}

let listRefreshing = false;

async function loadVideos(reset = false) {

    if (loading && !reset) return;

    loading = true;
    loadMoreButton.disabled = true;

    const requestId = ++listRequestId;
    const page = reset ? 0 : nextPage;

    if (reset) {

        nextPage = 0;

        listRefreshing = true;

        videoGrid.setAttribute('aria-busy', 'true');

        videoGrid.querySelectorAll('.video-card-open')
            .forEach(button =>
                button.setAttribute('aria-disabled', 'true')
            );

        selectedVideoIds.clear();

        selectionMessage.hidden = true;

        updateSelectionUI();
    }

    if (!videoGrid.childElementCount
        && emptyState.hidden) {

        libraryMessage.textContent = libraryText.loading;
    }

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

    const selectedDate = getSelectedLibraryDate();

    if (selectedDate) {
        params.set('date', selectedDate);
    }

    try {

        const result = await api(
            `/api/videos?${params.toString()}`
        );

        if (requestId !== listRequestId) return;

        const fragment = document.createDocumentFragment();

        for (const video of result.items) {

            renderVideo(video, fragment);
        }

        if (reset) {

            videoGrid.replaceChildren(fragment);

        } else {

            videoGrid.append(fragment);
        }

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

        if (selectedDate) {

            emptyState.querySelector('h2').textContent =
                libraryText.calendarEmpty;

            emptyState.querySelector('p').textContent =
                libraryText.calendarEmptyDescription;
        }

        firstUploadButton.hidden =
            filtered || Boolean(selectedDate);

        loadMoreButton.hidden = !result.hasNext;

        libraryMessage.textContent = '';

    } catch (error) {

        if (requestId === listRequestId) {

            if (reset) {

                videoGrid.replaceChildren();
                emptyState.hidden = true;
                loadMoreButton.hidden = true;
            }

            libraryMessage.textContent = error.message;
        }

    } finally {

        if (requestId === listRequestId) {

            loading = false;
            listRefreshing = false;

            videoGrid.removeAttribute('aria-busy');

            videoGrid.querySelectorAll('.video-card-open')
                .forEach(button =>
                    button.removeAttribute('aria-disabled')
                );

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

/* =========================================================
   Initialize
   ========================================================= */
initializeCategoryOptions();

updateFilterUI();

initializeLibraryView();
