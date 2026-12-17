const detailText = window.videoDetailMessages;

const videoDetail = document.getElementById('video-detail');
let videoId = videoDetail.dataset.videoId;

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

const metadataToggleButton =
    document.getElementById('metadata-toggle-button');

const metadataContent =
    document.getElementById('metadata-content');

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

const videoNavigation =
    document.getElementById('video-navigation');

const previousVideoButton =
    document.getElementById('previous-video-button');

const nextVideoButton =
    document.getElementById('next-video-button');

const backToLibrary =
    document.getElementById('back-to-library');

let availableCategories = [];
const MAX_VIDEO_CATEGORIES = 3;
let selectedCategoryIds = new Set();
let categoryById = new Map();
let categoriesLoaded = false;

let currentVideo = null;
let metadataEditing = false;
let interactionLocked = false;

let navigationSession = null;

let previousVideoId = null;
let nextVideoId = null;

let navigationLoading = false;

/* =========================================================
   Video navigation
   ========================================================= */

function initializeNavigationSession() {

    const params = new URLSearchParams(
        window.location.search
    );

    const token = params.get('nav');

    let stored = null;

    try {

        stored = JSON.parse(
            sessionStorage.getItem(
                'replay.videoNavigation'
            )
        );

    } catch (error) {

        console.warn(error);
    }

    if (stored
        && stored.token === token
        && Array.isArray(stored.visitedIds)
        && stored.visitedIds.includes(String(videoId))) {

        navigationSession = stored;

    } else {

        navigationSession = {
            token: crypto.randomUUID(),
            selectedCategory: '',
            favoritesOnly: false,
            visitedIds: [String(videoId)]
        };

        saveNavigationSession();

        const url = new URL(window.location.href);

        url.searchParams.set(
            'nav',
            navigationSession.token
        );

        history.replaceState(
            history.state,
            '',
            url
        );
    }
}

function saveNavigationSession() {

    sessionStorage.setItem(
        'replay.videoNavigation',
        JSON.stringify(navigationSession)
    );
}

function getNavigationParams() {

    const params = new URLSearchParams();

    if (navigationSession.selectedCategory === 'UNSORTED') {

        params.set('unsorted', 'true');

    } else if (navigationSession.selectedCategory) {

        params.set(
            'category',
            navigationSession.selectedCategory
        );
    }

    if (navigationSession.favoritesOnly) {

        params.set('favorite', 'true');
    }

    if (navigationSession.libraryView === 'calendar'
        && navigationSession.selectedDate) {

        params.set(
            'date',
            navigationSession.selectedDate
        );
    }

    return params;
}

function getLibraryUrl() {

    if (!navigationSession) return '/';

    const params = getNavigationParams();

    if (navigationSession.libraryView === 'calendar') {

        params.set('view', 'calendar');

    } else {

        params.set('view', 'list');
        params.delete('date');
    }

    if (navigationSession.loadedPages) {

        params.set(
            'returnNav',
            navigationSession.token
        );
    }

    const query = params.toString();

    return query ? `/?${query}` : '/';
}

function updateVideoNavigationUI() {

    const disabled =
        interactionLocked || navigationLoading;

    previousVideoButton.disabled =
        disabled || previousVideoId === null;

    nextVideoButton.disabled =
        disabled || nextVideoId === null;
}

async function loadVideoNavigation() {

    initializeNavigationSession();

    backToLibrary.href = getLibraryUrl();

    const libraryNav = document.querySelector(
        '.app-nav a.nav-item.active'
    );

    if (libraryNav) {

        libraryNav.href = getLibraryUrl();
    }

    videoNavigation.hidden = false;

    const ids = navigationSession.visitedIds;

    const index = ids.indexOf(String(videoId));

    previousVideoId = ids[index - 1] ?? null;
    nextVideoId = ids[index + 1] ?? null;

    // 두 방향 모두 방문 기록이 있으면 API 호출 불필요
    if (previousVideoId !== null
        && nextVideoId !== null) {

        updateVideoNavigationUI();

        return;
    }

    navigationLoading = true;

    updateVideoNavigationUI();

    try {

        const query = getNavigationParams().toString();

        const result = await api(
            `/api/videos/${videoId}/navigation`
            + (query ? `?${query}` : '')
        );

        previousVideoId ??= result.previousId;
        nextVideoId ??= result.nextId;

    } catch (error) {

        console.error(
            'Failed to load video navigation',
            error
        );

    } finally {

        navigationLoading = false;

        updateVideoNavigationUI();
    }
}

async function navigateVideo(id, direction) {

    if (id == null
        || !isVideoOwner()
        || interactionLocked
        || navigationLoading) {

        return;
    }

    if (metadataEditing
        && !window.confirm(detailText.discardChanges)) {

        return;
    }

    const targetId = String(id);

    if (targetId === videoId) return;

    setInteractionLocked(true);

    videoPlayer.pause();
    playerMessage.textContent = '';

    try {

        const [video, playback] = await Promise.all([
            api(`/api/videos/${targetId}`),
            api(`/api/videos/${targetId}/playback`)
        ]);

        if (!video.ownedByMe) {
            throw new Error(detailText.notFound);
        }

        const ids = navigationSession.visitedIds;

        if (!ids.includes(targetId)) {

            if (direction === 'previous') {
                ids.unshift(targetId);
            } else {
                ids.push(targetId);
            }
        }

        saveNavigationSession();

        history.replaceState(
            history.state,
            '',
            `/videos/${targetId}?nav=${navigationSession.token}`
        );

        videoId = targetId;
        videoDetail.dataset.videoId = targetId;

        renderLoadedVideo(video);
        applyPlayback(playback);

        await loadVideoNavigation();

    } catch (error) {

        playerMessage.textContent = error.status === 404
            ? detailText.notFound
            : error.message;

    } finally {

        setInteractionLocked(false);
    }
}

/* =========================================================
   Video information
   ========================================================= */

function renderVideoInformation(video) {

    const subtitle = [];

    if (!video.ownedByMe && video.ownerNickname) {
        subtitle.push(video.ownerNickname);
    }

    subtitle.push(formatVideoDateTime(video));

    videoSubtitle.textContent = subtitle.join(' · ');
    videoSubtitle.hidden = false;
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
        !isVideoOwner() || !metadataEditing || interactionLocked;

    metadataEditButton.textContent =
        metadataEditing ? detailText.save : detailText.edit;

    metadataEditButton.classList.toggle(
        'save-button',
        metadataEditing
    );

    metadataToggleButton.disabled =
        metadataEditing || interactionLocked;

    metadataFavorite.disabled =
        !isVideoOwner() || interactionLocked;

    metadataCancelButton.hidden = !metadataEditing;

    metadataEditButton.disabled =
        !isVideoOwner() || interactionLocked || !categoriesLoaded;

    metadataCancelButton.disabled = interactionLocked;

    deleteVideoButton.disabled = interactionLocked;


    metadataForm.classList.toggle(
        'editing',
        metadataEditing
    );

    categoryTree.hidden = !metadataEditing;

    refreshCategoryUI();
    updateVideoNavigationUI();

    const languageSelector =
        document.getElementById('language-select');

    if (languageSelector) {
        languageSelector.disabled =
            metadataEditing || interactionLocked;
    }
}

async function updateFavorite() {

    if (!isVideoOwner() || interactionLocked) return;

    const previousFavorite = currentVideo.favorite;

    const favorite = metadataFavorite.checked;

    setInteractionLocked(true);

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

        setInteractionLocked(false);
    }
}

function setMetadataEditing(value) {

    metadataEditing = isVideoOwner() && value;

    updateMetadataEditingUI();
}

function setInteractionLocked(value) {

    interactionLocked = value;

    updateMetadataEditingUI();
}

async function saveMetadata() {

    if (!isVideoOwner()
        || !metadataEditing
        || interactionLocked) {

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

    setInteractionLocked(true);

    metadataMessage.textContent = detailText.saving;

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

        metadataMessage.textContent = detailText.saved;

    } catch (error) {

        metadataMessage.textContent = error.message;

    } finally {

        setInteractionLocked(false);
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
            (detailText.categoriesUnavailable + ' ') + error.message;

    } finally {

        updateMetadataEditingUI();
    }
}

function selectCategory(category, checked) {

    if (checked) {

        if (!selectedCategoryIds.has(category.id)
            && selectedCategoryIds.size >= MAX_VIDEO_CATEGORIES) {
            return;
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
        || interactionLocked
        || !categoryId
        || selectedCategoryIds.has(categoryId)
        || selectedCategoryIds.size >= MAX_VIDEO_CATEGORIES;
}

function renderSelectedCategories() {

    selectedCategoriesContainer.replaceChildren();

    const count = document.getElementById(
        'category-selection-count'
    );

    count.hidden = !metadataEditing;
    count.textContent =
        `${selectedCategoryIds.size} / ${MAX_VIDEO_CATEGORIES}`;

    if (selectedCategoryIds.size === 0) {

        const empty = document.createElement('span');

        empty.className = 'category-tag unsorted';
        empty.textContent = detailText.unsorted;

        selectedCategoriesContainer.append(empty);

        return;
    }

    for (const [index, id] of Array.from(selectedCategoryIds).entries()) {

        const category = categoryById.get(id);

        if (!category) continue;

        const tag = document.createElement(
            metadataEditing ? 'button' : 'span'
        );

        tag.className = 'category-tag';

        tag.textContent = metadataEditing
            ? `${index + 1}. ${category.name}`
            : category.name;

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
        new Option(detailText.selectCategory, '')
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
        new Option(detailText.selectSubcategory, '')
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
            new Option(detailText.noSubcategories, '')
        );

        refreshCategoryUI();

        return;
    }

    categoryChildSelect.add(
        new Option(detailText.categoryGeneral.replace('%s', () => root.name), root.id)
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

    if (!isVideoOwner() || interactionLocked) return;

    const confirmed = window.confirm(

        (detailText.deleteConfirm.replace('%s', () => getVideoConfirmationLabel(currentVideo)) + '\n\n') +
        detailText.deleteWarning
    );

    if (!confirmed) return;

    setInteractionLocked(true);

    videoPlayer.pause();

    metadataMessage.textContent = detailText.deleting;

    try {

        await api(`/api/videos/${videoId}`, {

            method: 'DELETE'
        });

        window.location.assign(getLibraryUrl());

    } catch (error) {

        metadataMessage.textContent = error.message;

        setInteractionLocked(false);
    }
}


/* =========================================================
   Video detail
   ========================================================= */

function renderLoadedVideo(video) {

    currentVideo = video;
    metadataEditing = false;

    if (video.thumbnailUrl) {
        videoPlayer.poster = video.thumbnailUrl;
    } else {
        videoPlayer.removeAttribute('poster');
    }

    renderVideoInformation(video);
    populateMetadata(video);
    updateOwnershipUI();
    setMetadataEditing(false);

    detailHeader.hidden = false;
    detailContent.hidden = false;
    detailMessage.textContent = '';
}

function applyPlayback(playback) {

    videoPlayer.src = playback.url;
    videoPlayer.load();

    playerMessage.textContent = '';
}

async function loadVideoPlayback() {

    playerMessage.textContent = detailText.loadingVideo;

    try {

        const playback = await api(
            `/api/videos/${videoId}/playback`
        );

        applyPlayback(playback);

    } catch (error) {

        playerMessage.textContent = error.message;
    }
}

async function loadVideoDetail() {

    setInteractionLocked(true);

    detailMessage.textContent = detailText.loading;

    try {

        const video = await api(
            `/api/videos/${videoId}`
        );

        renderLoadedVideo(video);

        const tasks = [loadVideoPlayback()];

        if (isVideoOwner()) {

            tasks.push(
                loadCategoryOptions(),
                loadVideoNavigation()
            );

        } else {

            const params = new URLSearchParams(
                window.location.search
            );

            if (params.get('source') === 'shared') {

                backToLibrary.href = '/videos/shared';

                const libraryNav = document.querySelector(
                    '.app-nav a.nav-item.active'
                );

                if (libraryNav) {
                    libraryNav.href = '/videos/shared';
                }
            }
        }

        const results = await Promise.allSettled(tasks);

        for (const result of results) {
            if (result.status === 'rejected') {
                console.error(result.reason);
            }
        }

    } catch (error) {

        detailMessage.textContent = error.status === 404
            ? detailText.notFound
            : error.message;

    } finally {

        setInteractionLocked(false);
    }
}

function isVideoOwner() {
    return currentVideo?.ownedByMe === true;
}


function updateOwnershipUI() {

    const ownedByMe = isVideoOwner();

    metadataFavorite.closest('.favorite-check').hidden =
        !ownedByMe;

    metadataMemo.closest('.metadata-field').hidden =
        !ownedByMe;

    document.querySelector('.player-actions').hidden =
        !ownedByMe;

    if (!ownedByMe) {
        videoNavigation.hidden = true;
    }
}

/* =========================================================
   Events
   ========================================================= */

metadataEditButton.onclick = () => {

    if (!currentVideo || interactionLocked) return;

    if (!metadataEditing) {

        metadataMessage.textContent = '';

        setMetadataEditing(true);

    } else {

        metadataForm.requestSubmit();
    }
};

metadataCancelButton.onclick = () => {

    if (!currentVideo || interactionLocked) return;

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
        detailText.playbackError;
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

function setMetadataCollapsed(collapsed) {

    metadataContent.hidden = collapsed;

    metadataToggleButton.setAttribute(
        'aria-expanded',
        String(!collapsed)
    );

    sessionStorage.setItem(
        'replay.videoDetail.metadataCollapsed',
        String(collapsed)
    );
}

metadataToggleButton.onclick = () => {

    if (metadataEditing || interactionLocked) return;

    setMetadataCollapsed(!metadataContent.hidden);
};

previousVideoButton.onclick = () => {

    navigateVideo(previousVideoId, 'previous');
};

nextVideoButton.onclick = () => {

    navigateVideo(nextVideoId, 'next');
};

function confirmLibraryNavigation(event) {

    if (interactionLocked) {

        event.preventDefault();

        return;
    }

    if (metadataEditing
        && !window.confirm(
            detailText.discardChanges
        )) {

        event.preventDefault();
    }
}

backToLibrary.addEventListener(
    'click',
    confirmLibraryNavigation
);

document.querySelector('.app-nav a.nav-item.active')
    ?.addEventListener(
        'click',
        confirmLibraryNavigation
    );


/* =========================================================
   Initialize
   ========================================================= */
setMetadataCollapsed(
    sessionStorage.getItem(
        'replay.videoDetail.metadataCollapsed'
    ) === 'true'
);

loadVideoDetail();
