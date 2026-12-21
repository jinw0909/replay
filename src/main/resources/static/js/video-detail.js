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

const metadataFavorite = document.getElementById('metadata-favorite');
const metadataCapturedAt = document.getElementById('metadata-captured-at');
const metadataMemo = document.getElementById('metadata-memo');
const metadataMessage = document.getElementById('metadata-message');

const deleteVideoButton = document.getElementById('delete-video-button');

const favoriteMessage =
    document.getElementById('favorite-message');

const metadataEditButtons =
    document.querySelectorAll('[data-metadata-edit]');

const metadataActionGroups =
    document.querySelectorAll('[data-metadata-actions]');

const capturedAtValue =
    document.getElementById('metadata-captured-at-value');

const originalDateApply =
    document.getElementById('metadata-original-date-apply');

const originalDateValue =
    document.getElementById('metadata-original-date-value');

const memoValue =
    document.getElementById('metadata-memo-value');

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

const profileReturnUrl =
    window.ProfileVideoNavigation.detailReturnUrl();

if (profileReturnUrl) {
    backToLibrary.href = profileReturnUrl;
}


let availableCategories = [];
const MAX_VIDEO_CATEGORIES = 3;
let selectedCategoryIds = new Set();
let categoryById = new Map();
let categoriesLoaded = false;

let currentVideo = null;
let restoreOriginalCapturedAt = false;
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

    restoreOriginalCapturedAt = false;

    originalDateValue.textContent = video.originalCapturedAt
        ? video.originalCapturedAt.replace('T', ' ').slice(0, 16)
        : detailText.unset;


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

    metadataFavorite.setAttribute(
        'aria-pressed',
        String(video.favorite === true)
    );

    metadataCapturedAt.value = video.capturedAt
        ? video.capturedAt.slice(0, 10)
        : '';

    metadataMemo.value = video.memo || '';

    capturedAtValue.textContent =
        metadataCapturedAt.value || detailText.unset;

    capturedAtValue.classList.toggle(
        'empty',
        !metadataCapturedAt.value
    );

    memoValue.textContent =
        video.memo || detailText.unset;

    memoValue.classList.toggle('empty', !video.memo);


    metadataMessage.textContent = '';
}

function setFieldMessage(field, value) {

    const message = document.querySelector(
        `[data-metadata-message="${field}"]`
    );

    if (message) {
        message.textContent = value;
    }
}

function getCapturedAtDraft() {

    const date = metadataCapturedAt.value;

    if (!date) return null;

    const original = currentVideo?.originalCapturedAt;

    if (restoreOriginalCapturedAt
        && original
        && date === original.slice(0, 10)) {

        return original;
    }

    const time = currentVideo?.capturedAt
        ? currentVideo.capturedAt.slice(10)
        : 'T00:00:00';

    return date + time;
}

function updateOriginalDateUI() {

    const original = currentVideo?.originalCapturedAt;

    originalDateApply.disabled =
        interactionLocked
        || metadataEditing !== 'captured-at'
        || !original
        || getCapturedAtDraft() === original;
}

function updateMetadataEditingUI() {

    const owner = isVideoOwner();


    const editingCategories =
        metadataEditing === 'categories';

    const editingDate =
        metadataEditing === 'captured-at';

    const editingMemo =
        metadataEditing === 'memo';

    for (const button of metadataEditButtons) {

        const field = button.dataset.metadataEdit;

        button.hidden =
            !owner || metadataEditing === field;

        button.disabled =
            interactionLocked
            || Boolean(metadataEditing)
            || (field === 'categories' && !categoriesLoaded);
    }

    for (const group of metadataActionGroups) {

        group.hidden =
            !owner
            || metadataEditing !== group.dataset.metadataActions;

        group.querySelectorAll('button').forEach(button => {
            button.disabled = interactionLocked;
        });
    }

    const dateEditor = document.querySelector(
        '[data-metadata-input="captured-at"]'
    );

    const memoEditor = document.querySelector(
        '[data-metadata-input="memo"]'
    );

    dateEditor.hidden = !editingDate;
    memoEditor.hidden = !editingMemo;

    capturedAtValue.hidden = editingDate;
    memoValue.hidden = editingMemo;

    metadataCapturedAt.disabled =
        !editingDate || interactionLocked;

    updateOriginalDateUI();

    metadataMemo.disabled =
        !editingMemo || interactionLocked;

    categoryTree.hidden = !editingCategories;

    categoryRootSelect.disabled =
        !editingCategories || interactionLocked;

    const rootId = Number(categoryRootSelect.value);

    categoryChildSelect.disabled =
        !editingCategories
        || interactionLocked
        || !rootId
        || !availableCategories.some(
            category => category.parentId === rootId
                && category.active !== false
        );

    metadataFavorite.disabled =
        !owner || interactionLocked;

    deleteVideoButton.disabled =
        interactionLocked || Boolean(metadataEditing);

    metadataForm.classList.toggle(
        'editing',
        Boolean(metadataEditing)
    );

    refreshCategoryUI();
    updateVideoNavigationUI();

    const languageSelector =
        document.getElementById('language-select');

    if (languageSelector) {
        languageSelector.disabled =
            Boolean(metadataEditing) || interactionLocked;
    }
}

async function updateFavorite() {

    if (!isVideoOwner() || interactionLocked) return;

    const favorite = !currentVideo.favorite;

    favoriteMessage.textContent = '';

    setInteractionLocked(true);

    try {

        await api(`/api/videos/${videoId}/favorite`, {
            method: 'PATCH',
            body: JSON.stringify({ favorite })
        });

        currentVideo.favorite = favorite;

        metadataFavorite.setAttribute(
            'aria-pressed',
            String(favorite)
        );

    } catch (error) {

        favoriteMessage.textContent = error.message;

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
        || interactionLocked) return;

    const field = metadataEditing;
    let request;

    switch (field) {

        case 'categories':

            request = {
                categoryIds: Array.from(selectedCategoryIds)
            };

            break;

        case 'captured-at':

            request = {
                capturedAt: getCapturedAtDraft()
            };

            break;

        case 'memo':

            request = {
                memo: metadataMemo.value.trim() || null
            };

            break;

        default:
            return;
    }

    setInteractionLocked(true);
    setFieldMessage(field, detailText.saving);

    try {

        await api(
            `/api/videos/${videoId}/metadata/${field}`,
            {
                method: 'PUT',
                body: JSON.stringify(request)
            }
        );

        if (field === 'categories') {

            currentVideo.categories = request.categoryIds
                .map(id => categoryById.get(id))
                .filter(Boolean);

        } else {

            Object.assign(currentVideo, request);
        }

        populateMetadata(currentVideo);
        renderVideoInformation(currentVideo);

        setMetadataEditing(false);
        setFieldMessage(field, '');

    } catch (error) {

        setFieldMessage(field, error.message);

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

    if (metadataEditing !== 'categories'
        || interactionLocked) return;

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
        metadataEditing !== 'categories'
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

    count.hidden = metadataEditing !== 'categories';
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
            metadataEditing === 'categories' ? 'button' : 'span'
        );

        tag.className = 'category-tag';

        tag.textContent = metadataEditing === 'categories'
            ? `${index + 1}. ${category.name}`
            : category.name;

        if (metadataEditing === 'categories') {

            tag.type = 'button';
            tag.disabled = interactionLocked;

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

        window.location.assign(profileReturnUrl || getLibraryUrl());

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
    favoriteMessage.textContent = '';
    metadataEditing = false;

    document.querySelectorAll('[data-metadata-message]')
        .forEach(message => {
            message.textContent = '';
        });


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

            tasks.push(loadCategoryOptions());

            if (profileReturnUrl) {
                videoNavigation.hidden = true;
            } else {
                tasks.push(loadVideoNavigation());
            }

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

    metadataFavorite.hidden = !ownedByMe;

    metadataMemo.closest('[data-metadata-field]').hidden =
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

for (const button of metadataEditButtons) {

    button.onclick = () => {

        if (!isVideoOwner()
            || interactionLocked
            || metadataEditing) return;

        const field = button.dataset.metadataEdit;

        setFieldMessage(field, '');

        populateMetadata(currentVideo);
        setMetadataEditing(field);

        if (field === 'captured-at') {
            metadataCapturedAt.focus({ preventScroll: true });
        }

        if (field === 'memo') {
            metadataMemo.focus({ preventScroll: true });
        }
    };
}

document.querySelectorAll('[data-metadata-cancel]')
    .forEach(button => {

        button.onclick = () => {

            if (interactionLocked || !metadataEditing) return;

            setFieldMessage(metadataEditing, '');

            populateMetadata(currentVideo);
            setMetadataEditing(false);
        };
    });

metadataForm.onsubmit = event => {

    event.preventDefault();
    saveMetadata();
};

metadataCapturedAt.addEventListener('input', () => {

    restoreOriginalCapturedAt = false;

    updateOriginalDateUI();
});

originalDateApply.onclick = () => {

    if (originalDateApply.disabled) return;

    const original = currentVideo.originalCapturedAt;

    restoreOriginalCapturedAt = true;

    metadataCapturedAt.value = original.slice(0, 10);

    updateOriginalDateUI();
};

metadataFavorite.onclick = updateFavorite;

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
loadVideoDetail();
