function renderReorderIcon(button, path) {
    const ns = 'http://www.w3.org/2000/svg';

    const svg = document.createElementNS(ns, 'svg');

    svg.setAttribute('viewBox', '0 0 24 24');
    svg.setAttribute('width', '20');
    svg.setAttribute('height', '20');
    svg.setAttribute('fill', 'none');
    svg.setAttribute('stroke', 'currentColor');
    svg.setAttribute('stroke-width', '1.7');
    svg.setAttribute('stroke-linecap', 'round');
    svg.setAttribute('stroke-linejoin', 'round');
    svg.setAttribute('aria-hidden', 'true');

    const icon = document.createElementNS(ns, 'path');
    icon.setAttribute('d', path);

    svg.append(icon);
    button.replaceChildren(svg);
}

(() => {

    const text = window.profileVideoMessages;
    const ui = window.ProfileVideoUI;

    const baseUrl = '/api/me/profile/videos';

    const representative =
        document.getElementById('profile-representative-video');

    const list =
        document.getElementById('profile-video-list');

    const message =
        document.getElementById('profile-videos-message');

    const count =
        document.getElementById('profile-video-count');

    const orderEdit =
        document.getElementById('profile-order-edit');

    const orderCancel =
        document.getElementById('profile-order-cancel');

    const orderSave =
        document.getElementById('profile-order-save');

    const orderHint =
        document.getElementById('profile-order-hint');

    const MAX_VIDEOS_PER_CATEGORY =
        ui.MAX_VIDEOS_PER_CATEGORY;

    const categoryBar = document.getElementById(
        'profile-video-category-bar'
    );

    const requestedCategory = new URLSearchParams(
        window.location.search
    ).get('profileCategory');

    let selectedCategory = ui.categories.includes(requestedCategory)
        ? requestedCategory
        : null;

    const categoryTitle = document.getElementById(
        'profile-video-category-title'
    );
    let allVideos = [];

    const addLink =
        document.getElementById('profile-video-add');

    const addUrl = addLink.getAttribute('href');

    const limitMessage =
        document.getElementById('profile-video-limit-message');

    let initialized = false;

    let videos = [];
    let busy = false;

    let ordering = false;
    let originalVideos = [];

    let dragging = null;

    function orderChanged() {

        return videos.some(
            (video, index) =>
                video.videoId !== originalVideos[index]?.videoId
        );
    }

    function updateCapacityUI() {

        const full = videos.length >= MAX_VIDEOS_PER_CATEGORY;

        const disabled =
            !initialized || !selectedCategory || busy || ordering || full;

        categoryTitle.textContent = selectedCategory
            ? ui.categoryLabel(selectedCategory)
            : text.title;

        count.textContent = selectedCategory
            ? `${videos.length} / ${MAX_VIDEOS_PER_CATEGORY}`
            : '';

        addLink.setAttribute(
            'aria-disabled',
            String(disabled)
        );

        if (disabled) {

            addLink.removeAttribute('href');
            addLink.tabIndex = -1;

        } else {

            addLink.setAttribute(
                'href',
                ui.categoryUrl(addUrl, selectedCategory)
            );
            addLink.removeAttribute('tabindex');
        }

        limitMessage.hidden = !initialized || !selectedCategory || !full;
    }

    function selectCategory(category) {

        if (busy || ordering || !initialized) return;

        selectedCategory = category;

        videos = allVideos.filter(
            video => video.category === category
        );

        history.replaceState(
            history.state,
            '',
            ui.categoryUrl(window.location.href, category)
        );

        message.textContent = '';

        render();
    }

    function renderCategories() {

        categoryBar.replaceChildren();

        for (const category of ui.categories) {

            const categoryCount = allVideos.filter(
                video => video.category === category
            ).length;

            const button = ui.createButton(
                ui.categoryLabel(category) + ' (' + categoryCount + ')',
                () => selectCategory(category)
            );

            button.classList.add('profile-video-category-button');
            button.classList.toggle('populated', categoryCount > 0);

            button.setAttribute(
                'aria-pressed',
                String(category === selectedCategory)
            );

            button.disabled = !initialized || busy || ordering;

            const label = document.createElement('span');

            label.textContent =
                ui.categoryLabel(category) + ' (' + categoryCount + ')';

            button.replaceChildren(
                ui.createCategoryIcon(category),
                label
            );

            categoryBar.append(button);
        }
    }

    function updateOrderUI() {

        renderCategories();

        updateCapacityUI();

        orderEdit.hidden = ordering;
        orderEdit.disabled = busy || videos.length < 2;

        orderCancel.hidden = !ordering;
        orderCancel.disabled = busy;

        orderSave.hidden = !ordering;
        orderSave.disabled = busy || !orderChanged();

        orderHint.hidden = !ordering;

        list.classList.toggle(
            'ordering',
            ordering
        );
    }

    function moveVideo(from, to) {

        if (!ordering || busy
            || from < 0 || to < 0
            || from >= videos.length
            || to >= videos.length
            || from === to) return;

        const [video] = videos.splice(from, 1);

        videos.splice(to, 0, video);

        const scrollX = window.scrollX;
        const scrollY = window.scrollY;

        const cards = videos.map(createCard);

        list.replaceChildren(...cards);

        orderSave.disabled = busy || !orderChanged();

        window.scrollTo({
            left: scrollX,
            top: scrollY,
            behavior: 'instant'
        });
    }

    function createOrderActions(video) {

        const actions = document.createElement('div');

        actions.className = 'profile-order-actions';

        const index = videos.indexOf(video);

        const up = ui.createButton(
            '↑',
            () => moveVideo(index, index - 1)
        );

        renderReorderIcon(up, 'm6 15 6-6 6 6');
            up.setAttribute('aria-label', text.moveUp);
        up.title = text.moveUp;
        up.disabled = index === 0;

        const down = ui.createButton(
            '↓',
            () => moveVideo(index, index + 1)
        );

        renderReorderIcon(down, 'm6 9 6 6 6-6');
            down.setAttribute('aria-label', text.moveDown);
        down.title = text.moveDown;
        down.disabled = index === videos.length - 1;

        actions.append(up, down);

        return actions;
    }

    function createDragHandle(video) {

        const handle = document.createElement('span');

        handle.className = 'profile-order-handle';
        handle.textContent = '⠿';
        handle.setAttribute('aria-hidden', 'true');

        handle.addEventListener('pointerdown', event => {

            if (!ordering || busy
                || event.button !== 0
                || dragging) return;

            event.preventDefault();

            dragging = {
                videoId: video.videoId,
                pointerId: event.pointerId,
                handle
            };

            handle.setPointerCapture(event.pointerId);

            handle.closest('.profile-video-manage-card')
                .classList.add('dragging');
        });

        handle.addEventListener('pointermove', event => {

            if (!dragging
                || dragging.pointerId !== event.pointerId
                || dragging.handle !== handle) return;

            const target = document
                .elementFromPoint(event.clientX, event.clientY)
                ?.closest('.profile-video-manage-card');

            list.querySelectorAll('.drop-target')
                .forEach(item =>
                    item.classList.remove('drop-target')
                );

            if (target && list.contains(target)
                && target.dataset.videoId
                    !== String(video.videoId)) {

                target.classList.add('drop-target');
            }
        });

        handle.addEventListener('pointerup', event => {

            if (!dragging
                || dragging.pointerId !== event.pointerId
                || dragging.handle !== handle) return;

            const target = document
                .elementFromPoint(event.clientX, event.clientY)
                ?.closest('.profile-video-manage-card');

            const from = videos.findIndex(
                item => item.videoId === video.videoId
            );

            const to = target && list.contains(target)
                ? videos.findIndex(
                    item => String(item.videoId)
                        === target.dataset.videoId
                )
                : -1;

            clearDrag();

            moveVideo(from, to);
        });

        handle.addEventListener('pointercancel', clearDrag);
        handle.addEventListener('lostpointercapture', clearDrag);

        return handle;
    }

    function clearDrag() {

        dragging = null;

        list.querySelectorAll('.dragging, .drop-target')
            .forEach(item => {
                item.classList.remove(
                    'dragging',
                    'drop-target'
                );
            });
    }

    orderEdit.onclick = () => {

        if (busy || videos.length < 2) return;

        originalVideos = [...videos];
        ordering = true;

        message.textContent = '';

        render();
    };

    orderCancel.onclick = () => {

        if (busy) return;

        clearDrag();

        videos = [...originalVideos];
        ordering = false;

        message.textContent = '';

        render();
    };

    orderSave.onclick = async () => {

        if (!ordering || busy || !orderChanged()) return;

        setBusy(true);

        message.textContent = text.saving;

        try {

            await api(`${baseUrl}/order`, {
                method: 'PUT',
                body: JSON.stringify({
                    category: selectedCategory,
                    videoIds: videos.map(
                        video => video.videoId
                    )
                })
            });

            await loadVideos();

            ordering = false;
            originalVideos = [];

            message.textContent = text.orderSaved;

        } catch (error) {

            message.textContent = error.message;

        } finally {

            setBusy(false);
            render();
        }
    };

    window.addEventListener('beforeunload', event => {

        if (!ordering
            || (!orderChanged() && !busy)) return;

        event.preventDefault();
        event.returnValue = '';
    });

    const navigation = window.ProfileVideoNavigation;

    function detailThumbnail(video) {

        return navigation.thumbnail(
            ui,
            video,
            'profile-manage',
            () => ({
                profileCategory: selectedCategory,
                scrollY: navigation.scrollPosition(list)
            }),
            () => initialized && !busy && !ordering
        );
    }

    function createCard(video) {

        const card = document.createElement('div');

        card.className = 'profile-video-manage-card';
        card.dataset.videoId = String(video.videoId);

        if (ordering) {

            const info = document.createElement('div');

            info.className = 'profile-video-manage-info';
            ui.appendCategoryTags(info, video);
            info.append(ui.createDateWithMemo(video));

            card.append(
                createDragHandle(video),
                ui.createThumbnail(video),
                info,
                createOrderActions(video)
            );

            return card;
        }

        const info = document.createElement('div');

        info.className = 'profile-video-manage-info';

        ui.appendCategoryTags(info, video);
        info.append(ui.createDateWithMemo(video));

        const actions = document.createElement('div');

        actions.className = 'profile-video-actions';

        if (video.representative) {

            const button = ui.createButton(
                text.representative,
                () => mutate(
                    `${baseUrl}/${video.videoId}/representative`,
                    'DELETE'
                )
            );

            button.classList.add(
                'profile-video-representative-button'
            );

            button.title = text.unsetRepresentative;

            button.setAttribute(
                'aria-label',
                text.unsetRepresentative
            );

            actions.append(button);

        } else {

            actions.append(ui.createButton(
                text.setRepresentative,
                () => mutate(
                    `${baseUrl}/${video.videoId}/representative`,
                    'PUT'
                )
            ));
        }

        actions.append(ui.createButton(
            text.remove,
            () => {

                if (!window.confirm(text.removeConfirm)) {
                    return;
                }

                mutate(
                    `${baseUrl}/${video.videoId}`,
                    'DELETE'
                );
            }
        ));

        const [representativeAction, removeAction] = actions.children;

        function prependActionIcon(button, paths, filled = false) {

            const svg = document.createElementNS(
                'http://www.w3.org/2000/svg', 'svg'
            );

            svg.setAttribute('viewBox', '0 0 24 24');
            svg.setAttribute('fill', filled ? 'currentColor' : 'none');
            svg.setAttribute('stroke', 'currentColor');
            svg.setAttribute('stroke-width', '1.7');
            svg.setAttribute('stroke-linecap', 'round');
            svg.setAttribute('stroke-linejoin', 'round');
            svg.setAttribute('aria-hidden', 'true');

            for (const d of paths) {

                const path = document.createElementNS(
                    'http://www.w3.org/2000/svg', 'path'
                );

                path.setAttribute('d', d);
                svg.append(path);
            }

            button.prepend(svg);
        }

        prependActionIcon(
            representativeAction,
            ['m12 3 2.8 5.7 6.2.9-4.5 4.4 1.1 6.2-5.6-3-5.6 3 1.1-6.2L3 9.6l6.2-.9Z'],
            video.representative
        );

        prependActionIcon(
            removeAction,
            ['M6 12h12', 'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20Z']
        );

        const moveCategory = document.createElement('select');

        moveCategory.className =
            'category-dropdown profile-video-move-category';

        moveCategory.setAttribute(
            'aria-label',
            text.moveCategory
        );

        for (const category of ui.categories) {

            moveCategory.add(
                new Option(ui.categoryLabel(category), category)
            );
        }

        moveCategory.value = video.category;

        moveCategory.onchange = () => mutate(
            `${baseUrl}/${video.videoId}`,
            'PUT',
            { category: moveCategory.value }
        );

        info.append(moveCategory, actions);

        card.append(
            detailThumbnail(video),
            info
        );

        return card;
    }

    function getScrollContainer(element) {

        let parent = element.parentElement;

        while (parent && parent !== document.body) {

            const overflow = getComputedStyle(parent).overflowY;

            if (/^(auto|scroll)$/.test(overflow)
                && parent.scrollHeight > parent.clientHeight) {

                return parent;
            }

            parent = parent.parentElement;
        }

        return document.scrollingElement;
    }

    function render() {

        const scroller = getScrollContainer(list);

        const previousScrollTop = scroller.scrollTop;
        const previousListTop = list.getBoundingClientRect().top;

        renderContent();

        if (previousScrollTop > 0) {

            const difference =
                list.getBoundingClientRect().top - previousListTop;

            scroller.scrollTo({
                top: scroller.scrollTop + difference,
                behavior: 'instant'
            });
        }
    }

    function renderContent() {

        updateOrderUI();

        const main = allVideos.find(
            video => video.representative
        );

        const mainKey = main
            ? JSON.stringify([
                main.videoId,
                main.capturedAt,
                main.createdAt,
                main.durationMs,
                main.memo,
                main.categories
            ])
            : '';

        if (representative.dataset.renderKey !== mainKey) {

            representative.dataset.renderKey = mainKey;

            if (main) {

                representative.replaceChildren();

                ui.appendCategoryTags(representative, main);

                representative.append(
                    ui.createDateWithMemo(main),
                    detailThumbnail(main)
                );

            } else {

                representative.replaceChildren(
                    ui.emptyState(text.noRepresentative)
                );
            }
        }

        const cards = videos.length
            ? videos.map(createCard)
            : [ui.emptyState(
                selectedCategory
                    ? text.empty
                    : text.selectCategory
            )];

        list.replaceChildren(...cards);

        if (busy) {

            list.querySelectorAll('button, select')
                .forEach(element => element.disabled = true);
        }
    }

    function setBusy(value) {

        busy = value;
        render();
    }

    async function loadVideos(renderImmediately = true) {

        allVideos = await api(baseUrl);

        videos = selectedCategory
            ? allVideos.filter(
                video => video.category === selectedCategory
            )
            : [];

        if (selectedCategory) {
            history.replaceState(
                history.state,
                '',
                ui.categoryUrl(window.location.href, selectedCategory)
            );
        }

        initialized = true;

        if (renderImmediately) render();
    }

    async function mutate(url, method, body = null) {

        if (busy) return;

        busy = true;

        updateCapacityUI();

        orderEdit.disabled = true;

        categoryBar.querySelectorAll('button')
            .forEach(button => button.disabled = true);

        list.querySelectorAll('button, select')
            .forEach(element => element.disabled = true);

        list.setAttribute('aria-busy', 'true');

        try {

            await api(url, body === null
                ? { method }
                : { method, body: JSON.stringify(body) }
            );

            await loadVideos(false);

            message.textContent = '';

        } catch (error) {

            message.textContent = error.message;

        } finally {

            busy = false;

            list.removeAttribute('aria-busy');

            render();
        }
    }

    async function initialize() {

        const saved = navigation.readReturn('profile-manage');

        if (saved) {
            history.scrollRestoration = 'manual';
        }

        message.textContent = text.loading;

        try {

            await loadVideos();

            if (saved) {
                navigation.clearReturn();
                navigation.restoreScroll(list, saved);
            }

            message.textContent = '';

        } catch (error) {

            message.textContent = error.message;
        }
    }

    updateOrderUI();

    window.addEventListener('pageshow', event => {

        if (event.persisted && !busy && !ordering) {

            initialize();
        }
    });

    initialize();

})();
