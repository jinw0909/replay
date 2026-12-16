(() => {

    const text = window.profileVideoMessages;
    const ui = window.ProfileVideoUI;

    const baseUrl = '/api/me/profile/videos';

    const byId = id => document.getElementById(id);

    const list = byId('profile-video-picker-list');
    const message = byId('profile-video-picker-message');
    const category = byId('profile-video-category');
    const favorite = byId('profile-video-favorite');
    const loadMore = byId('profile-video-load-more');

    const MAX_PROFILE_VIDEOS = 10;

    const count = byId('profile-video-picker-count');

    const limitMessage =
        byId('profile-video-limit-message');

    const registeredIds = new Set();

    function isFull() {

        return registeredIds.size >= MAX_PROFILE_VIDEOS;
    }

    let page = 0;
    let loading = false;
    let busy = false;
    let initialized = false;

    function updateUI() {

        const disabled = !initialized || loading || busy;

        count.textContent = initialized
            ? `${registeredIds.size} / ${MAX_PROFILE_VIDEOS}`
            : '';

        limitMessage.hidden = !initialized || !isFull();

        category.disabled = disabled;
        favorite.disabled = disabled;
        loadMore.disabled = disabled;

        list.querySelectorAll('button')
            .forEach(button => {

                button.disabled =
                    disabled
                    || isFull()
                    || registeredIds.has(button.dataset.videoId);
            });
    }

    async function registerVideo(videoId, button) {

        const key = String(videoId);

        if (busy || loading || !initialized
            || isFull()
            || registeredIds.has(key)) return;

        busy = true;
        updateUI();

        message.textContent = text.loading;

        try {

            await api(
                `${baseUrl}/${videoId}`,
                { method: 'PUT' }
            );

            registeredIds.add(key);

            button.textContent = text.registered;

            message.textContent = '';

        } catch (error) {

            message.textContent = error.message;

        } finally {

            busy = false;
            updateUI();
        }
    }

    function createCard(video) {

        const card = document.createElement('div');

        card.className = 'profile-video-card';

        const key = String(video.id);

        const exists = registeredIds.has(key);

        const button = ui.createButton(
            exists ? text.registered : text.add,
            () => registerVideo(video.id, button)
        );

        button.dataset.videoId = key;
        button.disabled = exists || isFull();

        card.append(
            ui.createThumbnail(video),
            ui.createDate(video),
            button
        );

        return card;
    }

    async function loadCategories() {

        const categories = await api('/api/categories');

        for (const item of categories) {

            if (item.active === false || !item.code) {
                continue;
            }

            const option = document.createElement('option');

            option.value = item.code;
            option.textContent = item.name || item.code;

            category.append(option);
        }
    }

    async function loadVideos(reset = false) {

        if (loading || busy || !initialized) return;

        loading = true;
        updateUI();

        if (reset) {

            page = 0;
            list.replaceChildren();
            loadMore.hidden = true;
        }

        message.textContent = text.loading;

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
                `/api/videos?${params}`
            );

            for (const video of result.items) {

                list.append(createCard(video));
            }

            loadMore.hidden = !result.hasNext;

            page = result.page + 1;

            message.textContent =
                list.childElementCount === 0
                    ? text.noAvailable
                    : '';

        } catch (error) {

            message.textContent = error.message;

        } finally {

            loading = false;
            updateUI();
        }
    }

    category.onchange = () => loadVideos(true);
    favorite.onchange = () => loadVideos(true);
    loadMore.onclick = () => loadVideos();

    async function initialize() {

        updateUI();

        message.textContent = text.loading;

        try {

            const [registered] = await Promise.all([
                api(baseUrl),
                loadCategories()
            ]);

            for (const video of registered) {

                registeredIds.add(String(video.videoId));
            }

            initialized = true;

            await loadVideos(true);

        } catch (error) {

            message.textContent = error.message;

        } finally {

            updateUI();
        }
    }

    window.addEventListener('pageshow', async event => {

        if (!event.persisted || busy || loading) return;

        busy = true;
        updateUI();

        try {

            const registered = await api(baseUrl);

            registeredIds.clear();

            for (const video of registered) {

                registeredIds.add(String(video.videoId));
            }

            list.querySelectorAll('button[data-video-id]')
                .forEach(button => {

                    button.textContent =
                        registeredIds.has(button.dataset.videoId)
                            ? text.registered
                            : text.add;
                });

        } catch (error) {

            message.textContent = error.message;

        } finally {

            busy = false;
            updateUI();
        }
    });

    initialize();

})();
