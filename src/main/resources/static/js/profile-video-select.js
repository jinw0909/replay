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

    const MAX_VIDEOS_PER_CATEGORY =
        ui.MAX_VIDEOS_PER_CATEGORY;

    const targetCategory =
        ui.categoryFromUrl() || ui.categories[0];

    const targetLabel = document.createElement('span');

    targetLabel.textContent =
        ui.categoryLabel(targetCategory);

    byId('profile-video-target-category').replaceChildren(
        ui.createCategoryIcon(targetCategory),
        targetLabel
    );

    document.querySelectorAll(
        'a[href="/profile/videos"]'
    ).forEach(link => {

        link.href = ui.categoryUrl(
            link.href,
            targetCategory
        );
    });

    const count = byId('profile-video-picker-count');

    const limitMessage =
        byId('profile-video-limit-message');

    const registeredIds = new Map();

    function registeredCount() {

        return Array.from(registeredIds.values())
            .filter(value => value === targetCategory)
            .length;
    }

    function registeredLabel(videoId) {

        const category = registeredIds.get(videoId);

        return category
            ? text.registered + ' (' + ui.categoryLabel(category) + ')'
            : text.add;
    }

    function isFull() {

        return registeredCount() >= MAX_VIDEOS_PER_CATEGORY;
    }

    const navigation = window.ProfileVideoNavigation;

    let restoring = false;

    function detailThumbnail(video) {

        return navigation.thumbnail(
            ui,
            video,
            'profile-select',
            () => ({
                profileCategory: targetCategory,
                categoryFilter: category.value,
                favorite: favorite.checked,
                loadedPages: Math.max(page, 1),
                scrollY: navigation.scrollPosition(list)
            }),
            () => initialized && !busy && !loading && !restoring
        );
    }

    let page = 0;
    let loading = false;
    let busy = false;
    let registeringVideoId = null;
    let initialized = false;

    function updateUI() {

        const disabled = !initialized || loading || busy || restoring;

        count.textContent = initialized
            ? `${registeredCount()} / ${MAX_VIDEOS_PER_CATEGORY}`
            : '';

        limitMessage.hidden = !initialized || !isFull();

        category.disabled = disabled;
        favorite.disabled = disabled;
        loadMore.disabled = disabled;

        list.querySelectorAll('button[data-video-id]')
            .forEach(button => {

                button.disabled =
                    !initialized
                    || loading
                    || busy
                    || restoring
                    || isFull()
                    || registeredIds.has(button.dataset.videoId)
                    || registeringVideoId === button.dataset.videoId;

                button.setAttribute(
                    'aria-disabled',
                    String(button.disabled || busy)
                );
            });
    }

    async function registerVideo(videoId, button) {

        const key = String(videoId);

        if (busy || loading || restoring || !initialized
            || isFull()
            || registeredIds.has(key)) return;

        busy = true;
        registeringVideoId = key;

        button.setAttribute('aria-busy', 'true');

        updateUI();

        try {

            await api(
                `${baseUrl}/${videoId}`,
                {
                    method: 'PUT',
                    body: JSON.stringify({
                        category: targetCategory
                    })
                }
            );

            registeredIds.set(key, targetCategory);

            button.textContent = registeredLabel(key);

            message.textContent = '';

        } catch (error) {

            message.textContent = error.message;

        } finally {

            busy = false;
            registeringVideoId = null;

            button.removeAttribute('aria-busy');

            updateUI();
        }
    }

    function createCard(video) {

        const card = document.createElement('div');

        card.className = 'profile-video-card';

        const key = String(video.id);

        const exists = registeredIds.has(key);

        const button = ui.createButton(
            registeredLabel(key),
            () => registerVideo(video.id, button)
        );

        button.dataset.videoId = key;
        button.disabled = exists || isFull();

        const categorySlot = document.createElement('div');

        categorySlot.className = 'profile-picker-category-slot';

        ui.appendCategoryTags(categorySlot, video);


        card.append(
            categorySlot,
            ui.createDateWithMemo(video),
            detailThumbnail(video),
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

    async function restorePicker(saved) {

        restoring = true;
        history.scrollRestoration = 'manual';

        const filter = saved.categoryFilter || '';

        category.value = [...category.options].some(
            option => option.value === filter
        ) ? filter : '';

        favorite.checked = saved.favorite === true;

        updateUI();

        try {
            await loadVideos(true);

            const pages = Math.max(
                Number(saved.loadedPages) || 1, 1
            );

            while (page > 0 && page < pages && !loadMore.hidden) {

                const previousPage = page;

                await loadVideos();

                if (previousPage === page) break;
            }

            if (page > 0) {
                navigation.clearReturn();
                navigation.restoreScroll(list, saved);
            }

        } finally {
            restoring = false;
            updateUI();
        }
    }

    async function initialize() {

        updateUI();

        message.textContent = text.loading;

        try {

            const [registered] = await Promise.all([
                api(baseUrl),
                loadCategories()
            ]);

            for (const video of registered) {

                registeredIds.set(String(video.videoId), video.category);
            }

            initialized = true;

            const saved = navigation.readReturn('profile-select');

            if (saved) {
                await restorePicker(saved);
            } else {
                await loadVideos(true);
            }

        } catch (error) {

            message.textContent = error.message;

        } finally {

            updateUI();
        }
    }

    window.addEventListener('pageshow', async event => {

        if (!event.persisted || busy || loading || restoring) return;

        const saved = navigation.readReturn('profile-select');

        busy = true;
        updateUI();

        try {

            const registered = await api(baseUrl);

            registeredIds.clear();

            for (const video of registered) {

                registeredIds.set(String(video.videoId), video.category);
            }

            list.querySelectorAll('button[data-video-id]')
                .forEach(button => {

                    button.textContent =
                        registeredLabel(button.dataset.videoId);
                });

        } catch (error) {

            message.textContent = error.message;

        } finally {

            busy = false;
            updateUI();
        }

        if (saved) {
            await restorePicker(saved);
        }
    });

    initialize();

})();
