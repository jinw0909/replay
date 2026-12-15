(() => {

    const text = window.profileVideoMessages;

    const byId = id => document.getElementById(id);

    const representative = byId('profile-representative-video');
    const list = byId('profile-video-list');
    const message = byId('profile-videos-message');
    const addButton = byId('profile-video-add');

    const picker = byId('profile-video-picker');
    const pickerList = byId('profile-video-picker-list');
    const pickerMessage = byId('profile-video-picker-message');
    const category = byId('profile-video-category');
    const favorite = byId('profile-video-favorite');
    const loadMore = byId('profile-video-load-more');

    const playerDialog = byId('profile-video-player-dialog');
    const player = byId('profile-video-player');
    const playerMessage = byId('profile-video-player-message');

    const baseUrl = '/api/me/profile/videos';

    let videos = [];
    let page = 0;
    let loading = false;
    let busy = false;
    let categoriesLoaded = false;
    let playbackRequest = 0;

    function createButton(label, handler) {

        const button = document.createElement('button');

        button.type = 'button';
        button.className = 'profile-secondary-button';
        button.textContent = label;

        button.onclick = handler;

        return button;
    }

    function emptyState(label) {

        const element = document.createElement('div');

        element.className = 'profile-video-empty';
        element.textContent = label;

        return element;
    }

    function createThumbnail(video, handler) {

        const button = document.createElement('button');

        button.type = 'button';
        button.className = 'profile-video-thumbnail';
        button.setAttribute('aria-label', text.play);

        const icon = document.createElement('span');

        icon.className = 'profile-video-play-icon';
        icon.textContent = '▶';

        button.append(icon);

        if (video.thumbnailUrl) {

            const image = document.createElement('img');

            image.alt = '';
            image.loading = 'lazy';

            image.onerror = () => image.remove();

            image.src = video.thumbnailUrl;

            button.prepend(image);
        }

        if (video.durationMs != null) {

            const seconds = Math.floor(video.durationMs / 1000);

            const duration = document.createElement('span');

            duration.className = 'profile-video-duration';

            duration.textContent =
                Math.floor(seconds / 60)
                + ':'
                + String(seconds % 60).padStart(2, '0');

            button.append(duration);
        }

        button.onclick = handler;

        return button;
    }

    async function playVideo(videoId) {

        const request = ++playbackRequest;

        playerMessage.textContent = text.loading;

        player.removeAttribute('src');
        player.load();

        playerDialog.showModal();

        try {

            const result = await api(
                `/api/videos/${videoId}/playback`
            );

            if (!playerDialog.open
                || request !== playbackRequest) return;

            player.src = result.url;

            playerMessage.textContent = '';

            player.play().catch(() => {});

        } catch (error) {

            if (request === playbackRequest) {
                playerMessage.textContent = error.message;
            }
        }
    }

    function createRegisteredCard(video) {

        const card = document.createElement('div');

        card.className = 'profile-video-card';

        card.append(
            createThumbnail(
                video,
                () => playVideo(video.videoId)
            )
        );

        const date = document.createElement('p');

        date.className = 'profile-video-date';

        date.textContent = (
            video.capturedAt || video.registeredAt || ''
        ).slice(0, 10);

        card.append(date);

        const actions = document.createElement('div');

        actions.className = 'profile-video-actions';

        if (video.representative) {

            const badge = document.createElement('span');

            badge.className = 'profile-video-representative-label';
            badge.textContent = text.representative;

            actions.append(badge);

        } else {

            actions.append(
                createButton(
                    text.setRepresentative,
                    () => mutate(
                        `${baseUrl}/${video.videoId}/representative`,
                        'PUT'
                    )
                )
            );
        }

        actions.append(
            createButton(text.remove, () => {

                if (!window.confirm(text.removeConfirm)) return;

                mutate(
                    `${baseUrl}/${video.videoId}`,
                    'DELETE'
                );
            })
        );

        card.append(actions);

        return card;
    }

    function renderVideos() {

        representative.replaceChildren();
        list.replaceChildren();

        const mainVideo = videos.find(
            video => video.representative
        );

        if (mainVideo) {

            representative.append(
                createThumbnail(
                    mainVideo,
                    () => playVideo(mainVideo.videoId)
                )
            );

        } else {

            representative.append(
                emptyState(text.noRepresentative)
            );
        }

        if (!videos.length) {

            list.append(emptyState(text.empty));

            return;
        }

        for (const video of videos) {

            list.append(createRegisteredCard(video));
        }
    }

    async function loadVideos() {

        videos = await api(baseUrl);

        renderVideos();
    }

    function updateBusy(value) {

        busy = value;

        document.querySelectorAll(
            '.profile-videos-section button, '
            + '#profile-video-picker button, '
            + '#profile-video-picker select, '
            + '#profile-video-picker input'
        ).forEach(element => {
            element.disabled = value;
        });
    }

    async function mutate(url, method) {

        if (busy || loading) return;

        updateBusy(true);

        message.textContent = '';

        try {

            await api(url, { method });

            if (picker.open) {
                picker.close();
            }

            await loadVideos();

        } catch (error) {

            const target = picker.open
                ? pickerMessage
                : message;

            target.textContent = error.message;

        } finally {

            updateBusy(false);
        }
    }

    function createPickerCard(video) {

        const card = document.createElement('div');

        card.className = 'profile-video-card';

        const thumbnail = createThumbnail(
            video,
            () => {}
        );

        thumbnail.disabled = true;

        const date = document.createElement('p');

        date.className = 'profile-video-date';

        date.textContent = (
            video.capturedAt || video.createdAt || ''
        ).slice(0, 10);

        const exists = videos.some(
            registered => registered.videoId === video.id
        );

        const button = createButton(
            exists ? text.registered : text.add,
            () => mutate(
                `${baseUrl}/${video.id}`,
                'PUT'
            )
        );

        button.disabled = exists;

        card.append(thumbnail, date, button);

        return card;
    }

    async function loadCategories() {

        if (categoriesLoaded) return;

        const categories = await api('/api/categories');

        for (const item of categories) {

            if (item.active === false || !item.code) continue;

            const option = document.createElement('option');

            option.value = item.code;
            option.textContent = item.name || item.code;

            category.append(option);
        }

        categoriesLoaded = true;
    }

    async function loadPicker(reset = false) {

        if (loading || busy) return;

        loading = true;

        category.disabled = true;
        favorite.disabled = true;
        loadMore.disabled = true;

        if (reset) {

            page = 0;

            pickerList.replaceChildren();
        }

        pickerMessage.textContent = text.loading;

        try {

            const params = new URLSearchParams({
                page: String(page),
                size: '20',
                favorite: String(favorite.checked)
            });

            if (category.value === 'UNSORTED') {

                params.set('unsorted', 'true');

            } else if (category.value) {

                params.set('category', category.value);
            }

            const result = await api(
                `/api/videos?${params.toString()}`
            );

            for (const video of result.items) {

                pickerList.append(
                    createPickerCard(video)
                );
            }

            loadMore.hidden = !result.hasNext;

            pickerMessage.textContent =
                pickerList.childElementCount === 0
                    ? text.noAvailable
                    : '';

            page = result.page + 1;

        } catch (error) {

            pickerMessage.textContent = error.message;

            loadMore.hidden = true;

        } finally {

            loading = false;

            category.disabled = false;
            favorite.disabled = false;
            loadMore.disabled = false;
        }
    }

    addButton.onclick = async () => {

        if (busy || loading) return;

        picker.showModal();

        pickerMessage.textContent = text.loading;

        try {

            await loadCategories();

            await loadPicker(true);

        } catch (error) {

            pickerMessage.textContent = error.message;
        }
    };

    byId('profile-video-picker-close').onclick = () => {

        if (!busy) picker.close();
    };

    picker.addEventListener('cancel', event => {

        if (busy) event.preventDefault();
    });

    category.onchange = () => loadPicker(true);

    favorite.onchange = () => loadPicker(true);

    loadMore.onclick = () => loadPicker();

    byId('profile-video-player-close').onclick = () => {

        playerDialog.close();
    };

    playerDialog.addEventListener('close', () => {

        playbackRequest++;

        player.pause();

        player.removeAttribute('src');

        player.load();

        playerMessage.textContent = '';
    });

    player.addEventListener('error', () => {

        if (playerDialog.open && player.getAttribute('src')) {
            playerMessage.textContent = text.playbackError;
        }
    });

    addButton.disabled = true;

    loadVideos()
        .catch(error => {
            message.textContent = error.message;
        })
        .finally(() => {
            addButton.disabled = false;
        });

})();
