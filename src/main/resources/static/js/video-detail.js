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

const metadataFavorite = document.getElementById('metadata-favorite');
const metadataCapturedAt = document.getElementById('metadata-captured-at');
const metadataMemo = document.getElementById('metadata-memo');
const metadataMessage = document.getElementById('metadata-message');

const metadataEditButton = document.getElementById('metadata-edit-button');
const metadataCancelButton = document.getElementById('metadata-cancel-button');
const deleteVideoButton = document.getElementById('delete-video-button');

const selectedCategoriesContainer =
    document.getElementById('selected-categories');

const categoryTree =
    document.getElementById('category-tree');

const categoryRootSelect =
    document.getElementById('category-root');

const categoryChildSelect =
    document.getElementById('category-child');

const categoryAddButton =
    document.getElementById('category-add-button');

let availableCategories = [];
let selectedCategoryIds = new Set();
let categoryById = new Map();
let categoriesLoaded = false;

let currentVideo = null;
let metadataEditing = false;
let mutationInProgress = false;



/* =========================================================
   Video information
   ========================================================= */

function renderVideoInformation(video) {

    const names = (video.categories || [])
        .map(category => category.name);

    const date = new Date(
        video.capturedAt || video.createdAt
    ).toLocaleDateString();

    videoTitle.textContent = names.length > 0
        ? names.join(' · ')
        : 'Unsorted';

    videoSubtitle.textContent = date;
}


/* =========================================================
   Video metadata
   ========================================================= */

function populateMetadata(video) {

    selectedCategoryIds = new Set(
        (video.categories || []).map(
            category => category.id
        )
    );

    for (const category of video.categories || []) {

        categoryById.set(category.id, category);
    }

    renderCategoryTree();

    refreshCategoryUI();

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

    metadataEditButton.disabled =
        mutationInProgress || !categoriesLoaded;

    metadataCancelButton.disabled = mutationInProgress;

    deleteVideoButton.disabled = mutationInProgress;

    metadataForm.classList.toggle(
        'editing',
        metadataEditing
    );

    categoryTree.hidden = !metadataEditing;

    refreshCategoryUI();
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

        categoryIds: Array.from(selectedCategoryIds),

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

        currentVideo.categories = request.categoryIds
            .map(id => categoryById.get(id))
            .filter(Boolean);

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


async function loadCategoryOptions() {

    try {

        availableCategories = await api('/api/categories');

        for (const category of availableCategories) {
            categoryById.set(category.id, category);
        }

        categoriesLoaded = true;

        renderCategoryTree();

    } catch (error) {

        metadataMessage.textContent =
            'Unable to load categories. ' + error.message;

    } finally {

        updateMetadataEditingUI();
    }
}

function selectCategory(category, checked) {

    if (checked) {

        // 하위 카테고리를 선택하면 상위 카테고리 해제
        if (category.parentId !== null) {
            selectedCategoryIds.delete(category.parentId);
        }

        // 상위 카테고리를 선택하면 해당 하위 카테고리 해제
        for (const id of selectedCategoryIds) {

            if (categoryById.get(id)?.parentId === category.id) {

                selectedCategoryIds.delete(id);
            }
        }

        selectedCategoryIds.add(category.id);

    } else {

        selectedCategoryIds.delete(category.id);
    }

    refreshCategoryUI();
}

function refreshCategoryUI() {

    renderSelectedCategories();

    const categoryId = getSelectedCategoryId();

    categoryAddButton.disabled =
        !metadataEditing
        || mutationInProgress
        || !categoryId
        || selectedCategoryIds.has(categoryId);
}

function renderSelectedCategories() {

    selectedCategoriesContainer.replaceChildren();

    if (selectedCategoryIds.size === 0) {

        const empty = document.createElement('span');

        empty.className = 'category-tag unsorted';
        empty.textContent = 'Unsorted';

        selectedCategoriesContainer.append(empty);

        return;
    }

    for (const id of selectedCategoryIds) {

        const category = categoryById.get(id);

        if (!category) continue;

        const tag = document.createElement(
            metadataEditing ? 'button' : 'span'
        );

        tag.className = 'category-tag';

        tag.textContent = category.name;

        if (metadataEditing) {

            tag.type = 'button';

            tag.textContent += ' ×';

            tag.onclick = () => {

                selectedCategoryIds.delete(id);

                refreshCategoryUI();
            };
        }

        selectedCategoriesContainer.append(tag);
    }
}

function renderCategoryTree() {

    categoryRootSelect.replaceChildren(
        new Option('Select category', '')
    );

    const roots = availableCategories.filter(
        category =>
            category.parentId === null
            && category.active !== false
    );

    for (const root of roots) {

        categoryRootSelect.add(
            new Option(root.name, root.id)
        );
    }

    renderChildCategoryOptions();
}


function renderChildCategoryOptions() {

    categoryChildSelect.replaceChildren(
        new Option('Select subcategory', '')
    );

    categoryChildSelect.disabled = true;

    const rootId = Number(categoryRootSelect.value);

    const root = categoryById.get(rootId);

    if (!root) {

        refreshCategoryUI();

        return;
    }

    const children = availableCategories.filter(
        category =>
            category.parentId === rootId
            && category.active !== false
    );

    if (children.length === 0) {

        categoryChildSelect.replaceChildren(
            new Option('No subcategories', '')
        );

        refreshCategoryUI();

        return;
    }

    categoryChildSelect.add(
        new Option(`${root.name} (General)`, root.id)
    );

    for (const child of children) {

        categoryChildSelect.add(
            new Option(child.name, child.id)
        );
    }

    categoryChildSelect.disabled = false;

    refreshCategoryUI();
}

function getSelectedCategoryId() {

    if (!categoryRootSelect.value) {
        return null;
    }

    if (categoryChildSelect.disabled) {
        return Number(categoryRootSelect.value);
    }

    return categoryChildSelect.value
        ? Number(categoryChildSelect.value)
        : null;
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

        loadCategoryOptions();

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

categoryRootSelect.onchange = () => {

    renderChildCategoryOptions();
};

categoryChildSelect.onchange = () => {

    refreshCategoryUI();
};

categoryAddButton.onclick = () => {

    const categoryId = getSelectedCategoryId();

    const category = categoryById.get(categoryId);

    if (!category) return;

    selectCategory(category, true);
};




/* =========================================================
   Initialize
   ========================================================= */
loadVideoDetail();