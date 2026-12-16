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

    const MAX_PROFILE_VIDEOS = 10;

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

        const full = videos.length >= MAX_PROFILE_VIDEOS;

        const disabled =
            !initialized || busy || ordering || full;

        count.textContent =
            `${videos.length} / ${MAX_PROFILE_VIDEOS}`;

        addLink.setAttribute(
            'aria-disabled',
            String(disabled)
        );

        if (disabled) {

            addLink.removeAttribute('href');
            addLink.tabIndex = -1;

        } else {

            addLink.setAttribute('href', addUrl);
            addLink.removeAttribute('tabindex');
        }

        limitMessage.hidden = !initialized || !full;
    }

    function updateOrderUI() {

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

        render();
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

    function createCard(video) {

        const card = document.createElement('div');

        card.className = 'profile-video-manage-card';
        card.dataset.videoId = String(video.videoId);

        if (ordering) {

            card.append(
                createDragHandle(video),
                ui.createThumbnail(video),
                ui.createDate(video),
                createOrderActions(video)
            );

            return card;
        }

        const info = document.createElement('div');

        info.className = 'profile-video-manage-info';

        info.append(ui.createDate(video));

        const actions = document.createElement('div');

        actions.className = 'profile-video-actions';

        if (video.representative) {

            const label = document.createElement('span');

            label.className =
                'profile-video-representative-label';

            label.textContent = text.representative;

            actions.append(label);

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

        info.append(actions);

        card.append(
            ui.createThumbnail(video),
            info
        );

        return card;
    }

    function render() {

        representative.replaceChildren();
        list.replaceChildren();



        updateOrderUI();

        const main = videos.find(
            video => video.representative
        );

        if (main) {

            representative.append(
                ui.createThumbnail(main),
                ui.createDate(main)
            );

        } else {

            representative.append(
                ui.emptyState(text.noRepresentative)
            );
        }

        if (!videos.length) {

            list.append(
                ui.emptyState(text.empty)
            );

            return;
        }

        for (const video of videos) {

            list.append(createCard(video));
        }
    }

    function setBusy(value) {

        busy = value;

        updateOrderUI();

        list.querySelectorAll('button')
            .forEach(button => {
                button.disabled = value;
            });
    }

    async function loadVideos() {

        videos = await api(baseUrl);

        initialized = true;

        render();
    }

    async function mutate(url, method) {

        if (busy) return;

        setBusy(true);

        message.textContent = text.loading;

        try {

            await api(url, { method });

            await loadVideos();

            message.textContent = '';

        } catch (error) {

            message.textContent = error.message;

        } finally {

            setBusy(false);
        }
    }

    async function initialize() {

        message.textContent = text.loading;

        try {

            await loadVideos();

            message.textContent = '';

        } catch (error) {

            message.textContent = error.message;
        }
    }

    updateCapacityUI();

    window.addEventListener('pageshow', event => {

        if (event.persisted && !busy && !ordering) {

            initialize();
        }
    });

    initialize();

})();
