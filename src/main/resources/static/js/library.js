const uploadButton = document.getElementById('upload-button');
const firstUploadButton = document.getElementById('first-upload-button');
const videoInput = document.getElementById('video-input');
const uploadQueue = document.getElementById('upload-queue');
const uploadItems = document.getElementById('upload-items');

const videoGrid = document.getElementById('video-grid');
const emptyState = document.getElementById('empty-state');
const loadMoreButton = document.getElementById('load-more-button');
const libraryMessage = document.getElementById('library-message');

const playerDialog = document.getElementById('player-dialog');
const videoPlayer = document.getElementById('video-player');
const playerTitle = document.getElementById('player-title');
const playerMessage = document.getElementById('player-message');

const deleteVideoButton= document.getElementById('delete-video-button');

const filterAll = document.getElementById('filter-all');
const filterUnsorted = document.getElementById('filter-unsorted');
const filterFavorites = document.getElementById('filter-favorites');
const filterCategory = document.getElementById('filter-category');

const metadataForm = document.getElementById('video-metadata-form');
const metadataFields = document.getElementById('metadata-fields');

const metadataCategory = document.getElementById('metadata-category');
const metadataFavorite = document.getElementById('metadata-favorite');
const metadataCapturedAt = document.getElementById('metadata-captured-at');
const metadataMemo = document.getElementById('metadata-memo');
const metadataMessage = document.getElementById('metadata-message');

const metadataEditButton = document.getElementById('metadata-edit-button');

const metadataCancelButton = document.getElementById('metadata-cancel-button');

const playerCloseButton = playerDialog.querySelector('.close-button');



const PAGE_SIZE = 20;
const MAX_FILE_SIZE = 500 * 1024 * 1024;

let nextPage = 0;
let uploading = false;
let loading = false;
let listRequestId = 0;
let playbackRequestId = 0;
let selectedCategory = '';
let favoritesOnly = false;
let playerMutationInProgress = false;
let metadataEditing = false;

const VIDEO_CATEGORIES = [
    'FOREHAND',
    'BACKHAND',
    'SERVE',
    'RETURN',
    'VOLLEY',
    'SLICE',
    'SMASH',
    'FOOTWORK',
    'RALLY',
    'MATCH',
    'OTHER'
];


/* =========================================================
   API
   ========================================================= */

function getCsrfHeaders() {

    const headerName = document.querySelector(
        'meta[name="_csrf_header"]'
    )?.content;

    let token = document.querySelector(
        'meta[name="_csrf"]'
    )?.content;

    // Local: Spring Security csrf.spa()
    if (headerName === 'X-XSRF-TOKEN') {

        const cookie = document.cookie
            .split('; ')
            .find(value => value.startsWith('XSRF-TOKEN='));

        token = cookie
            ? decodeURIComponent(cookie.substring('XSRF-TOKEN='.length))
            : null;
    }

    if (!headerName || !token) {
        throw new Error('CSRF token unavailable. Reload the page.');
    }

    return {
        [headerName]: token
    };
}

async function api(url, options = {}) {

    const method = options.method || 'GET';

    const headers = {
        'Accept': 'application/json',
        ...options.headers
    };

    if (!['GET', 'HEAD'].includes(method.toUpperCase())) {
        Object.assign(headers, getCsrfHeaders());
    }

    if (options.body
        && !(options.body instanceof FormData)) {

        headers['Content-Type'] = 'application/json';
    }

    const response = await fetch(url, {
        ...options,
        headers,
        credentials: 'same-origin',
        cache: 'no-store'
    });

    if (response.redirected || response.status === 401) {
        throw new Error('Session expired. Please sign in again.');
    }

    if (!response.ok) {
        const error = new Error(`Request failed (${response.status})`);
        error.status = response.status;
        throw error;
    }

    if (response.status === 204) {
        return null;
    }

    return response.json();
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

                reject(new Error(`S3 upload failed (${xhr.status})`));
            }
        };

        xhr.onerror = () => {
            reject(new Error('Network error'));
        };

        xhr.ontimeout = () => {
            reject(new Error('Upload timed out'));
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
    status.textContent = 'Waiting';

    const progress = document.createElement('progress');
    progress.max = 100;
    progress.value = 0;

    const retry = document.createElement('button');
    retry.className = 'retry-button';
    retry.textContent = 'Retry';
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
            throw new Error('Unsupported video format');
        }

        if (file.size <= 0 || file.size > MAX_FILE_SIZE) {
            throw new Error('Invalid file size (max. 500 MiB)');
        }

        job.status.textContent = 'Checking video...';

        const sha256 = await calculateSha256(file);
        const durationMs = await getVideoDuration(file);

        const init = await api('/api/videos/upload/init', {
            method: 'POST',
            body: JSON.stringify({
                originalFilename: file.name,
                contentType,
                sizeBytes: file.size,
                sha256
            })
        });

        job.status.textContent = 'Uploading...';

        await uploadToS3(
            file,
            init.uploadUrl,
            init.headers,
            percent => {
                job.progress.value = percent;
                job.status.textContent = `Uploading... ${percent}%`;
            }
        );

        job.status.textContent = 'Verifying...';

        await api(
            `/api/videos/${init.videoId}/upload/complete`,
            {
                method: 'POST',
                body: JSON.stringify({ durationMs })
            }
        );

        job.status.textContent = 'Creating thumbnail...';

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
        job.status.textContent = 'Completed';
        job.item.classList.add('completed');

        job.file = null;

        removeUploadItem(job, 3000);

    } catch (error) {

        if (error.status === 409) {
            job.status.textContent =
                'Already registered or upload conflict';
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

function formatCategory(category) {

    if (!category) return 'Unsorted';

    return category.charAt(0)
        + category.slice(1).toLowerCase();
}

function initializeCategoryOptions() {

    for (const category of VIDEO_CATEGORIES) {

        filterCategory.add(
            new Option(formatCategory(category), category)
        );

        metadataCategory.add(
            new Option(formatCategory(category), category)
        );
    }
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

    filterCategory.value = selectedCategory;
}

function applyFilters() {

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

function formatDuration(durationMs) {

    if (!durationMs) return '--:--';

    const seconds = Math.floor(durationMs / 1000);

    const minutes = Math.floor(seconds / 60);
    const remainder = seconds % 60;

    return `${minutes}:${String(remainder).padStart(2, '0')}`;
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

    preview.append(playIcon, duration);

    if (video.favorite) {

        const favoriteBadge = document.createElement('span');

        favoriteBadge.className = 'video-favorite';
        favoriteBadge.textContent = '★';
        favoriteBadge.setAttribute('aria-label', 'Favorite');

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
    const filename = document.createElement('div');
    filename.className = 'video-filename';
    filename.textContent = video.originalFilename;

    const meta = document.createElement('div');
    meta.className = 'video-meta';

    const category = formatCategory(video.category);

    const date = new Date(
        video.capturedAt || video.createdAt
    ).toLocaleDateString();

    meta.textContent = `${category} · ${date}`;

    card.append(preview, filename, meta);

    card.onclick = () => openVideo(video);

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
    }

    libraryMessage.textContent = 'Loading...';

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
                ? 'No matching videos'
                : 'No videos yet';

        emptyState.querySelector('p').textContent =
            filtered
                ? 'Try another filter.'
                : 'Your tennis journey starts with your first replay.';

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


/* =========================================================
   Video player
   ========================================================= */

function populateMetadata(video) {

    metadataCategory.value = video.category || '';

    metadataFavorite.checked = video.favorite;

    metadataCapturedAt.value = video.capturedAt
        ? video.capturedAt.slice(0, 19)
        : '';

    metadataMemo.value = video.memo || '';

    metadataMessage.textContent = '';
}
function setPlayerBusy(value) {

    playerMutationInProgress = value;

    deleteVideoButton.disabled = value;
    playerCloseButton.disabled = value;

    updateMetadataEditingUI();
}

function updateMetadataEditingUI() {

    metadataFields.disabled =
        !metadataEditing || playerMutationInProgress;

    metadataEditButton.textContent =
        metadataEditing ? 'Save changes' : 'Edit';

    metadataEditButton.classList.toggle(
        'save-button',
        metadataEditing
    );

    metadataCancelButton.hidden = !metadataEditing;

    metadataEditButton.disabled =
        playerMutationInProgress;

    metadataCancelButton.disabled =
        playerMutationInProgress;

    metadataForm.classList.toggle(
        'editing',
        metadataEditing
    );
}

function setMetadataEditing(value) {

    metadataEditing = value;

    updateMetadataEditingUI();
}

async function saveMetadata(video) {

    if (playerMutationInProgress || !metadataEditing) {
        return;
    }

    const request = {

        category: metadataCategory.value || null,

        favorite: metadataFavorite.checked,

        memo: metadataMemo.value.trim() || null,

        capturedAt: metadataCapturedAt.value || null
    };

    setPlayerBusy(true);

    metadataMessage.textContent = 'Saving...';

    try {

        await api(`/api/videos/${video.id}/metadata`, {

            method: 'PUT',

            body: JSON.stringify(request)
        });

        Object.assign(video, request);

        setMetadataEditing(false);

        metadataMessage.textContent = 'Saved';

        await loadVideos(true);

    } catch (error) {

        metadataMessage.textContent = error.message;

    } finally {

        setPlayerBusy(false);
    }
}

async function openVideo(video) {

    const requestId = ++playbackRequestId;

    setMetadataEditing(false);

    setPlayerBusy(false);

    populateMetadata(video);

    metadataEditButton.onclick = () => {

        if (playerMutationInProgress) return;

        if (!metadataEditing) {

            metadataMessage.textContent = '';

            setMetadataEditing(true);

        } else {

            metadataForm.requestSubmit();
        }
    };

    metadataCancelButton.onclick = () => {

        if (playerMutationInProgress) return;

        populateMetadata(video);

        setMetadataEditing(false);
    };

    metadataForm.onsubmit = event => {

        event.preventDefault();

        saveMetadata(video);
    };

    deleteVideoButton.onclick = async () => {

        if (playerMutationInProgress) return;

        const confirmed = window.confirm(
            `Delete "${video.originalFilename}"?\n\n` +
            'This action cannot be undone.'
        );

        if (!confirmed) return;

        setPlayerBusy(true);

        videoPlayer.pause();

        metadataMessage.textContent = 'Deleting...';

        try {

            await api(`/api/videos/${video.id}`, {
                method: 'DELETE'
            });

            if (requestId === playbackRequestId
                && playerDialog.open) {

                setPlayerBusy(false);

                playerDialog.close();
            }

            await loadVideos(true);

        } catch (error) {

            if (requestId === playbackRequestId) {

                metadataMessage.textContent =
                    error.message;

            } else {

                libraryMessage.textContent =
                    error.message;
            }

        } finally {

            if (requestId === playbackRequestId) {
                setPlayerBusy(false);
            }
        }
    };

    playerTitle.textContent = video.originalFilename;
    playerMessage.textContent = 'Loading...';

    if (!playerDialog.open) {
        playerDialog.showModal();
    }

    try {

        const result = await api(
            `/api/videos/${video.id}/playback`
        );

        if (requestId !== playbackRequestId
            || !playerDialog.open) return;

        videoPlayer.src = result.url;
        videoPlayer.load();

        playerMessage.textContent = '';

    } catch (error) {

        if (requestId === playbackRequestId) {
            playerMessage.textContent = error.message;
        }
    }
}

playerDialog.addEventListener('close', () => {

    playbackRequestId++;

    videoPlayer.pause();
    videoPlayer.removeAttribute('src');
    videoPlayer.load();
});

playerDialog.addEventListener('cancel', event => {

    if (playerMutationInProgress) {
        event.preventDefault();
    }
});


/* =========================================================
   Initialize
   ========================================================= */
initializeCategoryOptions();

updateFilterUI();

loadVideos(true);