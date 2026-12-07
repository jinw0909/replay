const detailText = window.videoDetailMessages;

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

const metadataTitle =
    document.getElementById('metadata-title');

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

const sharingButton =
    document.getElementById('video-sharing-button');

const sharingDialog =
    document.getElementById('video-sharing-dialog');

const sharingForm =
    document.getElementById('video-sharing-form');

const sharingFields =
    document.getElementById('sharing-fields');

const sharingTargets =
    document.getElementById('sharing-targets');

const sharingTargetList =
    document.getElementById('sharing-target-list');

const sharingMessage =
    document.getElementById('sharing-message');

const sharingSaveButton =
    document.getElementById('sharing-save-button');

const sharingCancelButton =
    document.getElementById('sharing-cancel-button');

let availableCategories = [];
let selectedCategoryIds = new Set();
let categoryById = new Map();
let categoriesLoaded = false;

let currentVideo = null;
let metadataEditing = false;
let mutationInProgress = false;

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

    return params;
}

function getLibraryUrl() {

    if (!navigationSession) return '/';

    const params = getNavigationParams();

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
        mutationInProgress || navigationLoading;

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

function navigateVideo(id, direction) {

    if (id === null
        || mutationInProgress
        || navigationLoading) {

        return;
    }

    if (metadataEditing
        && !window.confirm(
            detailText.discardChanges
        )) {

        return;
    }

    const targetId = String(id);

    const ids = navigationSession.visitedIds;

    if (!ids.includes(targetId)) {

        if (direction === 'previous') {

            ids.unshift(targetId);

        } else {

            ids.push(targetId);
        }
    }

    saveNavigationSession();

    videoPlayer.pause();

    window.location.replace(
        `/videos/${targetId}?nav=${navigationSession.token}`
    );
}

/* =========================================================
   Video information
   ========================================================= */

function renderVideoInformation(video) {

    const description = video.title?.trim() || '';

    videoTitle.textContent = description;
    videoTitle.hidden = !description;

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

    metadataTitle.value = video.title || '';

    metadataCapturedAt.value = video.capturedAt
        ? video.capturedAt.slice(0, 10)
        : '';

    metadataMemo.value = video.memo || '';

    metadataMessage.textContent = '';
}

function updateMetadataEditingUI() {

    metadataFields.disabled =
        !isVideoOwner() || !metadataEditing || mutationInProgress;

    metadataEditButton.textContent =
        metadataEditing ? detailText.save : detailText.edit;

    metadataEditButton.classList.toggle(
        'save-button',
        metadataEditing
    );

    metadataToggleButton.disabled =
        metadataEditing || mutationInProgress;

    metadataFavorite.disabled =
        !isVideoOwner() || mutationInProgress;

    metadataCancelButton.hidden = !metadataEditing;

    metadataEditButton.disabled =
        !isVideoOwner() || mutationInProgress || !categoriesLoaded;

    metadataCancelButton.disabled = mutationInProgress;

    deleteVideoButton.disabled = mutationInProgress;

    sharingButton.disabled =
        !isVideoOwner()
        || metadataEditing
        || mutationInProgress;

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
            metadataEditing || mutationInProgress;
    }
}

async function updateFavorite() {

    if (!isVideoOwner() || mutationInProgress) return;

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

    metadataEditing = isVideoOwner() && value;

    updateMetadataEditingUI();
}

function setMutationInProgress(value) {

    mutationInProgress = value;

    updateMetadataEditingUI();
}

async function saveMetadata() {

    if (!isVideoOwner()
        || !metadataEditing
        || mutationInProgress) {

        return;
    }

    const capturedDate = metadataCapturedAt.value;

    const capturedTime = currentVideo.capturedAt
        ? currentVideo.capturedAt.slice(10)
        : 'T00:00:00';

    const request = {

        title: metadataTitle.value.trim() || null,

        categoryIds: Array.from(selectedCategoryIds),

        memo: metadataMemo.value.trim() || null,

        capturedAt: capturedDate
            ? capturedDate + capturedTime
            : null
    };

    setMutationInProgress(true);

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
            (detailText.categoriesUnavailable + ' ') + error.message;

    } finally {

        updateMetadataEditingUI();
    }
}

function selectCategory(category, checked) {

    if (checked) {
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
        empty.textContent = detailText.unsorted;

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

    if (!isVideoOwner() || mutationInProgress) return;

    const confirmed = window.confirm(

        (detailText.deleteConfirm.replace('%s', () => getVideoConfirmationLabel(currentVideo)) + '\n\n') +
        detailText.deleteWarning
    );

    if (!confirmed) return;

    setMutationInProgress(true);

    videoPlayer.pause();

    metadataMessage.textContent = detailText.deleting;

    try {

        await api(`/api/videos/${videoId}`, {

            method: 'DELETE'
        });

        window.location.assign(getLibraryUrl());

    } catch (error) {

        metadataMessage.textContent = error.message;

        setMutationInProgress(false);
    }
}


/* =========================================================
   Video detail
   ========================================================= */

async function loadVideoDetail() {

    detailMessage.textContent = detailText.loading;

    detailHeader.hidden = true;
    detailContent.hidden = true;

    try {

        currentVideo = await api(
            `/api/videos/${videoId}`
        );

        if (currentVideo.thumbnailUrl) {

            videoPlayer.poster = currentVideo.thumbnailUrl;

        } else {

            videoPlayer.removeAttribute('poster');
        }

        renderVideoInformation(currentVideo);

        populateMetadata(currentVideo);

        updateOwnershipUI();

        setMetadataEditing(false);

        detailHeader.hidden = false;
        detailContent.hidden = false;

        detailMessage.textContent = '';

        if (isVideoOwner()) {

            loadCategoryOptions();

            loadVideoNavigation();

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

    } catch (error) {

        detailMessage.textContent = error.status === 404
            ? detailText.notFound
            : error.message;

        return;
    }

    playerMessage.textContent = detailText.loadingVideo;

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

    metadataTitle.closest('.metadata-field').hidden =
        !ownedByMe && !currentVideo.title?.trim();

    if (!ownedByMe) {
        videoNavigation.hidden = true;
    }
}

/* =========================================================
   Video sharing
   ========================================================= */

function getSharingMode() {

    return sharingForm.querySelector(
        'input[name="sharingMode"]:checked'
    ).value;
}

function updateSharingUI() {

    sharingTargets.hidden =
        getSharingMode() !== 'SELECTED';
}

function renderSharingTargets(connections, selectedIds) {

    sharingTargetList.replaceChildren();

    const selected = new Set(
        selectedIds.map(String)
    );

    if (connections.length === 0) {

        const empty = document.createElement('p');

        empty.textContent = detailText.noConnections;

        sharingTargetList.append(empty);

        return;
    }

    for (const connection of connections) {

        const label = document.createElement('label');
        label.className = 'sharing-target';

        const checkbox = document.createElement('input');

        checkbox.type = 'checkbox';
        checkbox.name = 'connectionId';
        checkbox.value = connection.connectionId;

        checkbox.checked = selected.has(
            String(connection.connectionId)
        );

        const information = document.createElement('span');

        const name = document.createElement('strong');

        name.textContent =
            connection.nickname || connection.username;

        const type = document.createElement('small');

        type.textContent = connection.type === 'COACH'
            ? detailText.coach
            : detailText.observer;

        information.append(name, type);

        label.append(checkbox, information);

        sharingTargetList.append(label);
    }
}

async function openSharingDialog() {

    if (!isVideoOwner()
        || metadataEditing
        || mutationInProgress) {

        return;
    }

    setMutationInProgress(true);

    metadataMessage.textContent = detailText.loading;

    try {

        const [sharing, connections] = await Promise.all([
            api(`/api/videos/${videoId}/sharing`),
            api('/api/me/connections')
        ]);

        const connectionIds = sharing.connectionIds || [];

        const targets = [
            connections.coach,
            ...(connections.observers || [])
        ].filter(Boolean);

        renderSharingTargets(targets, connectionIds);

        const mode = sharing.visibility === 'PUBLIC'
            ? 'PUBLIC'
            : connectionIds.length > 0
                ? 'SELECTED'
                : 'PRIVATE';

        sharingForm.querySelector(
            `input[name="sharingMode"][value="${mode}"]`
        ).checked = true;

        sharingMessage.textContent = '';

        updateSharingUI();

        metadataMessage.textContent = '';

        sharingDialog.showModal();

    } catch (error) {

        metadataMessage.textContent = error.message;

    } finally {

        setMutationInProgress(false);
    }
}

async function saveSharing(event) {

    event.preventDefault();

    if (!isVideoOwner() || mutationInProgress) {
        return;
    }

    const mode = getSharingMode();

    const connectionIds = mode === 'SELECTED'
        ? Array.from(
            sharingTargetList.querySelectorAll(
                'input:checked'
            ),
            input => Number(input.value)
        )
        : [];

    if (mode === 'SELECTED'
        && connectionIds.length === 0) {

        sharingMessage.textContent =
            detailText.selectSharingTarget;

        return;
    }

    const request = {
        visibility: mode === 'PUBLIC'
            ? 'PUBLIC'
            : 'PRIVATE',
        connectionIds
    };

    setMutationInProgress(true);

    sharingFields.disabled = true;
    sharingSaveButton.disabled = true;
    sharingCancelButton.disabled = true;

    sharingMessage.textContent = detailText.saving;

    try {

        await api(`/api/videos/${videoId}/sharing`, {

            method: 'PUT',

            body: JSON.stringify(request)
        });

        currentVideo.visibility = request.visibility;

        sharingDialog.close();

        metadataMessage.textContent = detailText.saved;

    } catch (error) {

        sharingMessage.textContent = error.message;

    } finally {

        sharingFields.disabled = false;
        sharingSaveButton.disabled = false;
        sharingCancelButton.disabled = false;

        setMutationInProgress(false);
    }
}


/* =========================================================
   Events
   ========================================================= */

sharingButton.onclick = openSharingDialog;

sharingForm.onchange = updateSharingUI;

sharingForm.onsubmit = saveSharing;

sharingCancelButton.onclick = () => {
    sharingDialog.close();
};

sharingDialog.addEventListener('cancel', event => {

    if (mutationInProgress) {
        event.preventDefault();
    }
});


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

    if (metadataEditing || mutationInProgress) return;

    setMetadataCollapsed(!metadataContent.hidden);
};

previousVideoButton.onclick = () => {

    navigateVideo(previousVideoId, 'previous');
};

nextVideoButton.onclick = () => {

    navigateVideo(nextVideoId, 'next');
};

function confirmLibraryNavigation(event) {

    if (mutationInProgress) {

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