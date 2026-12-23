(() => {

    const page = document.querySelector('.chat-page');
    const connectionId = page.dataset.connectionId;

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
                && previous.pathname.startsWith('/users/')
                && history.length > 1) {

                event.preventDefault();
                history.back();
            }
        });

    const baseApi = '/api/me/conversations';
    const connectionApi = `${baseApi}/connections/${connectionId}`;

    const status = $('chat-status');
    const scroll = $('chat-scroll');
    const container = $('chat-messages');
    const olderButton = $('chat-load-older');
    const input = $('chat-input');
    const sendButton = $('chat-send');

    let context = null;
    let messages = [];
    let nextBeforeId = null;
    let hasMore = false;
    let busy = false;

    function element(tag, className = '', content = '') {

        const node = document.createElement(tag);
        node.className = className;
        node.textContent = content;

        return node;
    }

    let lastMarkedId = 0;
    let markingRead = false;

    async function markVisibleRead() {

        if (document.hidden || markingRead) return;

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

        sendButton.disabled =
            !allowed || busy || !input.value.trim();

        olderButton.disabled = busy;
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

            const bubble = element(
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

            row.append(bubble, time);
            fragment.append(row);
        });

        if (start === 0) {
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

        if (busy) return;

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

            markVisibleRead();
            status.textContent = '';

        } catch (error) {

            status.textContent = error.message;

        } finally {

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

        if (busy || !context?.canSend || !content) {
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

        if (!document.hidden) {
            refresh();
        }
    });

    window.setInterval(() => {

        if (!document.hidden) {
            refresh();
        }

    }, 5000);

    refresh(true);

})();
