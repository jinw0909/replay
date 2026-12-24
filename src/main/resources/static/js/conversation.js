(() => {

    const page = document.querySelector('.chat-page');
    const rosterConnectionId = page.dataset.rosterConnectionId;

    const text = window.chatText;
    const $ = id => document.getElementById(id);

    document.querySelector('.chat-back')
        .addEventListener('click', event => {

            if (event.button !== 0
                || event.ctrlKey
                || event.metaKey
                || event.shiftKey
                || event.altKey) return;

            const from =
                new URLSearchParams(location.search).get('from');

            if (from !== 'profile' || !document.referrer) return;

            const previous = new URL(document.referrer);

            if (previous.origin === location.origin
                && previous.pathname.startsWith('/players/')
                && history.length > 1) {

                event.preventDefault();
                history.back();
            }
        });

    const baseApi = '/api/me/conversations';
    const connectionApi = `${baseApi}/roster-connections/${rosterConnectionId}`;

    const status = $('chat-status');
    const scroll = $('chat-scroll');
    const container = $('chat-messages');
    const olderButton = $('chat-load-older');
    const input = $('chat-input');
    const sendButton = $('chat-send');
    const attachButton = $('chat-attach');

    const pickerStorageKey =
        'replay.chatPicker.' + rosterConnectionId;

    let openingPicker = false;

    let context = null;
    let messages = [];
    let nextBeforeId = null;
    let hasMore = false;
    let busy = false;
    let restoringChat = false;

    function element(tag, className = '', content = '') {

        const node = document.createElement(tag);
        node.className = className;
        node.textContent = content;

        return node;
    }

    let lastMarkedId = 0;
    let markingRead = false;

    async function markVisibleRead() {

        if (document.hidden || markingRead || restoringChat
            || openingPicker || getChatReturnState()) return;

        const conversationId = context?.conversationId;
        const messageId = messages.at(-1)?.messageId;

        if (!conversationId
            || !messageId
            || messageId <= lastMarkedId) return;

        const remaining =
            scroll.scrollHeight
            - scroll.scrollTop
            - scroll.clientHeight;

        if (remaining > 4) return;

        markingRead = true;

        try {

            await api(
                `${baseApi}/${conversationId}/read`,
                {
                    method: 'POST',
                    body: JSON.stringify({ messageId })
                }
            );

            lastMarkedId = messageId;

            document.dispatchEvent(
                new CustomEvent('messages:unread-changed')
            );

        } catch (error) {

            console.warn('Read update failed', error);

        } finally {

            markingRead = false;
        }
    }

    function scrollToBottom() {
        scroll.scrollTop = scroll.scrollHeight;
    }

    function isNearBottom() {
        return scroll.scrollHeight
            - scroll.scrollTop
            - scroll.clientHeight < 80;
    }

    function updateControls() {

        const allowed = context?.canSend === true;

        input.disabled = !allowed;

        const blocked = busy || openingPicker || restoringChat;

        sendButton.disabled =
            !allowed || blocked || !input.value.trim();

        attachButton.disabled = !allowed || blocked;

        olderButton.disabled = blocked;
        olderButton.hidden = !hasMore;

        $('chat-readonly').hidden =
            !context || allowed;
    }

    function renderHeader(player) {

        const name = player.nickname || player.username;

        $('chat-name').textContent = name;

        const avatar = $('chat-avatar');

        if (avatar.dataset.rendered === 'true') return;

        const placeholder = element(
            'span',
            '',
            Array.from(name || '?')[0].toUpperCase()
        );

        avatar.append(placeholder);
        avatar.dataset.rendered = 'true';

        if (player.profileImageUrl) {

            const image = document.createElement('img');

            image.alt = '';
            image.hidden = true;

            image.onload = () => {
                placeholder.hidden = true;
                image.hidden = false;
            };

            image.onerror = () => image.remove();

            avatar.append(image);
            image.src = player.profileImageUrl;
        }
    }

    function formatVideoDuration(value) {

        if (value == null) return '';

        const seconds = Math.floor(Number(value) / 1000);

        if (!Number.isFinite(seconds) || seconds < 0) return '';

        return Math.floor(seconds / 60)
            + ':'
            + String(seconds % 60).padStart(2, '0');
    }

    let activeInlineVideo = null;

    function stopInlineVideo() {

        const active = activeInlineVideo;

        activeInlineVideo = null;

        active?.stop();
    }

    window.addEventListener('pagehide', stopInlineVideo);

    function findMessageRow(messageId) {

        return Array.from(
            container.querySelectorAll('[data-message-id]')
        ).find(row => row.dataset.messageId === String(messageId));
    }

    function saveChatReturnState(messageId, pickerToken = null) {

        const row = findMessageRow(messageId);

        history.replaceState({
            ...history.state,

            chatVideoReturn: {
                rosterConnectionId,
                conversationId: context?.conversationId,
                messageId,
                pickerToken,

                oldestId: messages[0]?.messageId,
                scrollTop: scroll.scrollTop,

                offset: row
                    ? row.getBoundingClientRect().top
                        - scroll.getBoundingClientRect().top
                    : 0,

                draft: input.value
            }
        }, '');

        history.scrollRestoration = 'manual';
    }

    function readPickerSession() {

        try {
            return JSON.parse(
                sessionStorage.getItem(pickerStorageKey)
            );
        } catch {
            return null;
        }
    }

    function pickerWasSent(state) {

        const session = readPickerSession();

        return Boolean(
            state?.pickerToken
            && session?.token === state.pickerToken
            && session.sent === true
        );
    }

    attachButton.onclick = () => {

        if (busy || restoringChat || openingPicker
            || !context?.canSend) return;

        openingPicker = true;

        updateControls();

        const url = '/messages/roster-connections/'
            + encodeURIComponent(rosterConnectionId)
            + '/videos/select';

        try {

            const token = crypto.randomUUID();

            const bounds = scroll.getBoundingClientRect();

            const anchor = [...container.querySelectorAll(
                '[data-message-id]'
            )].find(row => {

                const rect = row.getBoundingClientRect();

                return rect.bottom > bounds.top
                    && rect.top < bounds.bottom;
            });

            sessionStorage.setItem(
                pickerStorageKey,
                JSON.stringify({
                    token,
                    sent: false
                })
            );

            saveChatReturnState(
                anchor?.dataset.messageId,
                token
            );

            window.location.assign(
                url + '?returnToken=' + encodeURIComponent(token)
            );

        } catch {

            window.location.assign(url);
        }
    };

    function getChatReturnState() {

        const state = history.state?.chatVideoReturn;

        return state?.rosterConnectionId === rosterConnectionId
            ? state
            : null;
    }

    function clearChatReturnState() {

        const state = { ...history.state };

        const token = state.chatVideoReturn?.pickerToken;

        if (token && readPickerSession()?.token === token) {

            try {
                sessionStorage.removeItem(pickerStorageKey);
            } catch {}
        }

        delete state.chatVideoReturn;

        history.replaceState(state, '');
    }

    async function restoreChatState(state, loadOlder = false) {

        if (state?.pickerToken
            && (pickerWasSent(state)
                || state.conversationId !== context?.conversationId)) {

            input.value = state.draft || '';

            resizeInput();
            scrollToBottom();
            clearChatReturnState();
            updateControls();

            return;
        }

        if (!state
            || state.conversationId !== context?.conversationId) {
            clearChatReturnState();
            return;
        }

        let changed = false;
        let attempts = 0;

        while (
            loadOlder
            && hasMore
            && nextBeforeId
            && state.oldestId
            && messages[0]?.messageId > state.oldestId
            && attempts < 20
        ) {

            attempts++;

            const beforeId = nextBeforeId;

            try {

                const result = await api(
                    `${baseApi}/${context.conversationId}/messages`
                    + `?beforeId=${beforeId}`
                );

                messages = [
                    ...result.messages,
                    ...messages
                ];

                nextBeforeId = result.nextBeforeId;
                hasMore = result.hasMore;

                changed = true;

                if (!result.messages.length
                    || nextBeforeId === beforeId) break;

            } catch (error) {

                console.warn('Chat history restore failed', error);
                break;
            }
        }

        if (changed) {
            renderMessages();
        }

        input.value = state.draft || '';
        resizeInput();
        updateControls();

        const row = findMessageRow(state.messageId);

        if (row) {

            scroll.scrollTop +=
                row.getBoundingClientRect().top
                - scroll.getBoundingClientRect().top
                - state.offset;

        } else {

            scroll.scrollTop = state.scrollTop || 0;
        }

        clearChatReturnState();
    }

    window.addEventListener('pageshow', async event => {

        if (!event.persisted) return;

        openingPicker = false;

        updateControls();

        const state = getChatReturnState();

        if (!state) return;

        if (pickerWasSent(state)) {

            await refresh(true);
            return;
        }

        restoringChat = true;

        try {
            await restoreChatState(state);
        } finally {
            restoringChat = false;
            updateControls();
            markVisibleRead();
        }
    });

    function createVideoMessage(message) {

        const video = message.video;

        if (!video?.available) {

            return element(
                'div',
                'chat-bubble chat-video-unavailable',
                text.videoUnavailable
            );
        }

        const card = element(
            'div',
            'chat-bubble chat-video-card'
        );

        const poster = element(
            'button',
            'chat-video-poster'
        );

        poster.type = 'button';
        poster.setAttribute('aria-label', text.videoPlay);

        const detail = element(
            'a',
            'chat-video-detail-link',
            '↗ ' + text.videoDetail
        );

        detail.href = '/messages/roster-connections/'
            + encodeURIComponent(rosterConnectionId)
            + '/videos/'
            + encodeURIComponent(message.conversationId)
            + '/'
            + encodeURIComponent(message.messageId);

        detail.addEventListener('click', event => {

            if (event.button !== 0
                || event.ctrlKey
                || event.metaKey
                || event.shiftKey
                || event.altKey) return;

            saveChatReturnState(message.messageId);
        });

        if (video.thumbnailUrl) {

            const image = document.createElement('img');

            image.alt = '';
            image.draggable = false;
            image.onerror = () => image.remove();
            image.src = video.thumbnailUrl;

            poster.append(image);
        }

        const play = element(
            'span',
            'chat-video-play',
            '▶'
        );

        play.setAttribute('aria-hidden', 'true');

        poster.append(play);

        const duration = formatVideoDuration(video.durationMs);

        if (duration) {

            poster.append(element(
                'span',
                'chat-video-duration',
                duration
            ));
        }

        const status = element(
            'div',
            'chat-video-status'
        );

        status.hidden = true;
        status.setAttribute('role', 'status');

        card.append(poster, detail, status);

        let player = null;
        let generation = 0;

        function stop() {

            ++generation;

            if (player) {

                player.pause();
                player.removeAttribute('src');
                player.load();
                player.remove();

                player = null;
            }

            poster.hidden = false;
            poster.disabled = false;
            detail.hidden = false;
            poster.removeAttribute('aria-busy');
            status.hidden = true;
        }

        poster.addEventListener('click', async () => {

            if (activeInlineVideo?.card === card) return;

            stopInlineVideo();

            const current = ++generation;

            activeInlineVideo = { card, stop };

            poster.disabled = true;
            poster.setAttribute('aria-busy', 'true');
            status.hidden = true;

            try {

                const result = await api(
                    `${baseApi}/${message.conversationId}`
                    + `/messages/${message.messageId}/video/playback`
                );

                if (current !== generation || !card.isConnected) return;

                if (!result.url) {
                    throw new Error(text.videoUnavailable);
                }

                player = document.createElement('video');

                player.className = 'chat-inline-player';
                player.controls = true;
                player.playsInline = true;
                player.preload = 'metadata';

                player.addEventListener('play', () => {
                    if (current === generation) detail.hidden = true;
                });

                player.addEventListener('pause', () => {
                    if (current === generation) detail.hidden = false;
                });

                player.addEventListener('ended', () => {
                    if (current === generation) detail.hidden = false;
                });

                player.addEventListener('error', () => {

                    if (current !== generation) return;

                    stopInlineVideo();

                    status.textContent = text.videoUnavailable;
                    status.hidden = false;
                });

                card.insertBefore(player, detail);

                poster.hidden = true;

                player.src = result.url;

                player.play().catch(() => {});

            } catch (error) {

                if (current !== generation) return;

                stopInlineVideo();

                status.textContent = error.message;
                status.hidden = false;
            }
        });

        return card;
    }

    function renderMessages(start = 0) {

        const fragment = document.createDocumentFragment();

        let previousDay = start > 0
            ? new Date(messages[start - 1].createdAt).toDateString()
            : null;

        messages.slice(start).forEach(message => {

            const date = new Date(message.createdAt);
            const day = date.toDateString();

            if (day !== previousDay) {

                fragment.append(element(
                    'div',
                    'chat-date',
                    date.toLocaleDateString(text.language, {
                        year: 'numeric',
                        month: 'long',
                        day: 'numeric'
                    })
                ));

                previousDay = day;
            }

            const row = element(
                'div',
                message.mine
                    ? 'chat-message mine'
                    : 'chat-message received'
            );

            const bubble = message.type === 'VIDEO'
                ? createVideoMessage(message)
                : element(
                    'div',
                    'chat-bubble',
                    message.content
                );

            const time = element(
                'time',
                'chat-time',
                date.toLocaleTimeString(text.language, {
                    hour: 'numeric',
                    minute: '2-digit'
                })
            );

            time.dateTime = message.createdAt;

            row.dataset.messageId = String(message.messageId);

            row.append(bubble, time);
            fragment.append(row);
        });

        if (start === 0) {
            stopInlineVideo();
            container.replaceChildren(fragment);
        } else {
            container.append(fragment);
        }

        updateControls();
    }

    async function loadLatest(conversationId, forceBottom = false) {

        const result = await api(
            `${baseApi}/${conversationId}/messages`
        );

        const nearBottom = isNearBottom();

        const oldTop = scroll.scrollTop;

        const knownIds = new Set(
            messages.map(message => message.messageId)
        );

        const overlap = result.messages.some(
            message => knownIds.has(message.messageId)
        );

        let renderFrom = 0;

        if (!messages.length || !overlap) {

            messages = result.messages;
            nextBeforeId = result.nextBeforeId;
            hasMore = result.hasMore;

        } else {

            const newMessages = result.messages.filter(
                message => !knownIds.has(message.messageId)
            );

            const lastId = messages.at(-1).messageId;

            if (newMessages.every(message => message.messageId > lastId)) {
                renderFrom = messages.length;
            }

            messages.push(...newMessages);

            messages.sort(
                (a, b) => a.messageId - b.messageId
            );
        }

        renderMessages(renderFrom);

        if (forceBottom || nearBottom || !overlap) {
            scrollToBottom();
        } else {
            scroll.scrollTop = oldTop;
        }

        markVisibleRead();
    }

    async function refresh(initial = false) {

        if (busy || openingPicker || restoringChat) return;

        const returnState = initial
            ? getChatReturnState()
            : null;

        if (returnState) {
            restoringChat = true;
            page.classList.add('is-restoring-chat');
        }

        busy = true;
        updateControls();

        try {

            context = await api(connectionApi);

            renderHeader(context.player);

            const latestId = messages.at(-1)?.messageId;
            const serverId = context.lastMessage?.messageId;

            if (context.conversationId
                && (initial || latestId !== serverId)) {

                await loadLatest(
                    context.conversationId,
                    initial
                );
            }

            if (returnState) {
                await restoreChatState(returnState, true);
                restoringChat = false;
            }

            markVisibleRead();
            status.textContent = '';

        } catch (error) {

            status.textContent = error.message;

        } finally {

            if (returnState) {
                restoringChat = false;
                page.classList.remove('is-restoring-chat');
            }

            busy = false;
            updateControls();
        }
    }

    olderButton.addEventListener('click', async () => {

        if (busy || !nextBeforeId) return;

        busy = true;
        updateControls();

        try {

            const oldHeight = scroll.scrollHeight;
            const oldTop = scroll.scrollTop;

            const result = await api(
                `${baseApi}/${context.conversationId}/messages`
                    + `?beforeId=${nextBeforeId}`
            );

            messages = [
                ...result.messages,
                ...messages
            ];

            nextBeforeId = result.nextBeforeId;
            hasMore = result.hasMore;

            renderMessages();

            scroll.scrollTop =
                oldTop + scroll.scrollHeight - oldHeight;

        } catch (error) {

            status.textContent = error.message;

        } finally {

            busy = false;
            updateControls();
        }
    });

    $('chat-form').addEventListener('submit', async event => {

        event.preventDefault();

        const content = input.value.trim();

        if (busy || openingPicker || restoringChat
            || !context?.canSend || !content) {
            return;
        }

        busy = true;
        updateControls();

        try {

            const message = await api(
                `${connectionApi}/messages`,
                {
                    method: 'POST',
                    body: JSON.stringify({ content })
                }
            );

            if (input.value.trim() === content) {
                input.value = '';
                resizeInput();
            }

            context.conversationId = message.conversationId;

            await loadLatest(
                message.conversationId,
                true
            );

            status.textContent = '';

        } catch (error) {

            status.textContent = error.message;

        } finally {

            busy = false;
            updateControls();
        }
    });

    function resizeInput() {

        input.style.height = 'auto';

        const style = getComputedStyle(input);

        const borders =
            parseFloat(style.borderTopWidth)
            + parseFloat(style.borderBottomWidth);

        const height = input.scrollHeight + borders;

        input.style.height =
            Math.max(44, Math.min(height, 120)) + 'px';

        input.style.overflowY =
            height > 120 ? 'auto' : 'hidden';
    }

    // Desktop drag scrolling

    let mouseDrag = null;

    scroll.addEventListener('pointerdown', event => {

        if (event.pointerType !== 'mouse'
            || event.button !== 0
            || !event.isPrimary
            || scroll.scrollHeight <= scroll.clientHeight) return;

        if (event.target.closest(
            '.chat-bubble, .chat-time, .chat-date, a, button, input, textarea'
        )) return;

        mouseDrag = {
            pointerId: event.pointerId,
            startY: event.clientY,
            startTop: scroll.scrollTop
        };

        scroll.setPointerCapture(event.pointerId);
        event.preventDefault();
    });

    scroll.addEventListener('pointermove', event => {

        if (!mouseDrag
            || event.pointerId !== mouseDrag.pointerId) return;

        const delta = event.clientY - mouseDrag.startY;

        if (!scroll.classList.contains('is-mouse-dragging')
            && Math.abs(delta) < 5) return;

        scroll.classList.add('is-mouse-dragging');

        scroll.scrollTop = mouseDrag.startTop - delta;
    });

    function stopMouseDrag(event) {

        if (!mouseDrag
            || event.pointerId !== mouseDrag.pointerId) return;

        mouseDrag = null;

        scroll.classList.remove('is-mouse-dragging');

        if (scroll.hasPointerCapture(event.pointerId)) {
            scroll.releasePointerCapture(event.pointerId);
        }
    }

    scroll.addEventListener('pointerup', stopMouseDrag);
    scroll.addEventListener('pointercancel', stopMouseDrag);
    scroll.addEventListener('lostpointercapture', stopMouseDrag);

    let scrollTimer;

    const thumb = $('chat-scroll-thumb');

    scroll.addEventListener('scroll', () => {

        markVisibleRead();

        const viewport = scroll.clientHeight;
        const total = scroll.scrollHeight;

        if (total <= viewport) {

            thumb.classList.remove('is-visible');
            return;
        }

        const height = Math.min(
            viewport,
            Math.max(24, viewport * viewport / total)
        );

        const progress = Math.min(
            1,
            Math.max(0, scroll.scrollTop / (total - viewport))
        );

        const offset = (viewport - height) * progress;

        thumb.style.height = `${height}px`;
        thumb.style.transform = `translateY(${offset}px)`;

        thumb.classList.add('is-visible');

        clearTimeout(scrollTimer);

        scrollTimer = setTimeout(() => {

            thumb.classList.remove('is-visible');

        }, 700);

    }, { passive: true });

    input.addEventListener('input', () => {

        resizeInput();
        updateControls();
    });

    input.addEventListener('keydown', event => {

        if (event.key === 'Enter'
            && !event.shiftKey
            && !event.isComposing
            && event.keyCode !== 229
            && window.matchMedia('(pointer: fine)').matches) {

            event.preventDefault();

            $('chat-form').requestSubmit();
        }
    });

    document.addEventListener('visibilitychange', () => {

        if (!document.hidden && !getChatReturnState()) {
            refresh();
        }
    });

    window.setInterval(() => {

        if (!document.hidden) {
            refresh(Boolean(getChatReturnState()));
        }

    }, 5000);

    refresh(true);

})();
