const videoDetail = document.getElementById('video-detail');
const videoId = videoDetail.dataset.videoId;

const videoTitle = document.getElementById('video-title');
const videoSubtitle = document.getElementById('video-subtitle');
const videoPlayer = document.getElementById('video-player');
const playerMessage = document.getElementById('player-message');

const detailMessage = document.getElementById('detail-message');
const detailHeader = document.querySelector('.video-detail-header');
const detailContent = document.querySelector('.video-detail-content');

const metadataForm = document.getElementById('video-metadata-form');
const metadataFields = document.getElementById('metadata-fields');

const metadataCategory = document.getElementById('metadata-category');
const metadataFavorite = document.getElementById('metadata-favorite');
const metadataCapturedAt = document.getElementById('metadata-captured-at');
const metadataMemo = document.getElementById('metadata-memo');
const metadataMessage = document.getElementById('metadata-message');

const metadataEditButton = document.getElementById('metadata-edit-button');
const metadataCancelButton = document.getElementById('metadata-cancel-button');
const deleteVideoButton = document.getElementById('delete-video-button');

let currentVideo = null;
let metadataEditing = false;
let mutationInProgress = false;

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
   Video information
   ========================================================= */

function formatCategory(category) {

    if (!category) return 'Unsorted';

    return category.charAt(0)
        + category.slice(1).toLowerCase();
}

function renderVideoInformation(video) {

    const category = formatCategory(video.category);

    const date = new Date(
        video.capturedAt || video.createdAt
    ).toLocaleDateString();

    videoTitle.textContent =
        video.title || category;

    videoSubtitle.textContent =
        `${category} · ${date}`;
}


/* =========================================================
   Video metadata
   ========================================================= */

function initializeCategoryOptions() {

    for (const category of VIDEO_CATEGORIES) {

        metadataCategory.add(
            new Option(formatCategory(category), category)
        );
    }
}

function populateMetadata(video) {

    metadataCategory.value = video.category || '';

    metadataFavorite.checked = video.favorite;

    metadataCapturedAt.value = video.capturedAt
        ? video.capturedAt.slice(0, 10)
        : '';

    metadataMemo.value = video.memo || '';

    metadataMessage.textContent = '';
}

function updateMetadataEditingUI() {

    metadataFields.disabled =
        !metadataEditing || mutationInProgress;

    metadataEditButton.textContent =
        metadataEditing ? 'Save changes' : 'Edit';

    metadataEditButton.classList.toggle(
        'save-button',
        metadataEditing
    );

    metadataFavorite.disabled =
        !currentVideo || mutationInProgress;

    metadataCancelButton.hidden = !metadataEditing;

    metadataEditButton.disabled = mutationInProgress;

    metadataCancelButton.disabled = mutationInProgress;

    deleteVideoButton.disabled = mutationInProgress;

    metadataForm.classList.toggle(
        'editing',
        metadataEditing
    );
}

async function updateFavorite() {

    if (!currentVideo || mutationInProgress) return;

    const previousFavorite = currentVideo.favorite;

    const favorite = metadataFavorite.checked;

    setMutationInProgress(true);

    try {

        await api(`/api/videos/${videoId}/favorite`, {

            method: 'PATCH',

            body: JSON.stringify({ favorite })
        });

        currentVideo.favorite = favorite;

    } catch (error) {

        metadataFavorite.checked = previousFavorite;

        metadataMessage.textContent = error.message;

    } finally {

        setMutationInProgress(false);
    }
}

function setMetadataEditing(value) {

    metadataEditing = value;

    updateMetadataEditingUI();
}

function setMutationInProgress(value) {

    mutationInProgress = value;

    updateMetadataEditingUI();
}

async function saveMetadata() {

    if (!currentVideo
        || !metadataEditing
        || mutationInProgress) {

        return;
    }

    const capturedDate = metadataCapturedAt.value;

    const capturedTime = currentVideo.capturedAt
        ? currentVideo.capturedAt.slice(10)
        : 'T00:00:00';

    const request = {

        category: metadataCategory.value || null,

        memo: metadataMemo.value.trim() || null,

        capturedAt: capturedDate
            ? capturedDate + capturedTime
            : null
    };

    setMutationInProgress(true);

    metadataMessage.textContent = 'Saving...';

    try {

        await api(`/api/videos/${videoId}/metadata`, {

            method: 'PUT',

            body: JSON.stringify(request)
        });

        Object.assign(currentVideo, request);

        populateMetadata(currentVideo);

        renderVideoInformation(currentVideo);

        setMetadataEditing(false);

        metadataMessage.textContent = 'Saved';

    } catch (error) {

        metadataMessage.textContent = error.message;

    } finally {

        setMutationInProgress(false);
    }
}


/* =========================================================
   Video deletion
   ========================================================= */

async function deleteVideo() {

    if (!currentVideo || mutationInProgress) return;

    const confirmed = window.confirm(

        `Delete "${videoTitle.textContent}"?\n\n` +
        'This action cannot be undone.'
    );

    if (!confirmed) return;

    setMutationInProgress(true);

    videoPlayer.pause();

    metadataMessage.textContent = 'Deleting...';

    try {

        await api(`/api/videos/${videoId}`, {

            method: 'DELETE'
        });

        window.location.assign('/');

    } catch (error) {

        metadataMessage.textContent = error.message;

        setMutationInProgress(false);
    }
}


/* =========================================================
   Video detail
   ========================================================= */

async function loadVideoDetail() {

    detailMessage.textContent = 'Loading...';

    detailHeader.hidden = true;
    detailContent.hidden = true;

    try {

        currentVideo = await api(
            `/api/videos/${videoId}`
        );

        renderVideoInformation(currentVideo);

        populateMetadata(currentVideo);

        setMetadataEditing(false);

        detailHeader.hidden = false;
        detailContent.hidden = false;

        detailMessage.textContent = '';

    } catch (error) {

        detailMessage.textContent = error.status === 404
            ? 'Video not found.'
            : error.message;

        return;
    }

    playerMessage.textContent = 'Loading video...';

    try {

        const playback = await api(
            `/api/videos/${videoId}/playback`
        );

        videoPlayer.src = playback.url;

        videoPlayer.load();

        playerMessage.textContent = '';

    } catch (error) {

        playerMessage.textContent = error.message;
    }
}


/* =========================================================
   Events
   ========================================================= */

metadataEditButton.onclick = () => {

    if (!currentVideo || mutationInProgress) return;

    if (!metadataEditing) {

        metadataMessage.textContent = '';

        setMetadataEditing(true);

    } else {

        metadataForm.requestSubmit();
    }
};

metadataCancelButton.onclick = () => {

    if (!currentVideo || mutationInProgress) return;

    populateMetadata(currentVideo);

    setMetadataEditing(false);
};

metadataForm.onsubmit = event => {

    event.preventDefault();

    saveMetadata();
};

metadataFavorite.onchange = updateFavorite;

deleteVideoButton.onclick = deleteVideo;

videoPlayer.addEventListener('error', () => {

    playerMessage.textContent =
        'Unable to play this video.';
});




/* =========================================================
   Initialize
   ========================================================= */

initializeCategoryOptions();

loadVideoDetail();