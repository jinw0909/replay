(() => {

    const text = window.messageListText;
    const list = document.getElementById('conversation-list');
    const status = document.getElementById('messages-status');
    const empty = document.getElementById('conversation-empty');

    let loading = false;
    let renderedRows = new Map();

    function element(tag, className = '', content = '') {

        const node = document.createElement(tag);

        node.className = className;
        node.textContent = content;

        return node;
    }

    function formatTime(value) {

        if (!value) return '';

        const date = new Date(value);

        if (Number.isNaN(date.getTime())) return '';

        const now = new Date();

        if (date.toDateString() === now.toDateString()) {

            return date.toLocaleTimeString(text.language, {
                hour: 'numeric',
                minute: '2-digit'
            });
        }

        return date.toLocaleDateString(text.language, {
            month: 'short',
            day: 'numeric',
            ...(date.getFullYear() !== now.getFullYear()
                ? { year: 'numeric' }
                : {})
        });
    }

    function createAvatar(player) {

        const avatar = element('div', 'conversation-avatar');

        const placeholder = element(
            'span',
            '',
            Array.from(
                player.nickname || player.username || '?'
            )[0].toUpperCase()
        );

        avatar.append(placeholder);

        if (player.profileImageUrl) {

            const image = document.createElement('img');

            image.alt = '';
            image.hidden = true;

            image.onload = () => {
                placeholder.hidden = true;
                image.hidden = false;
            };

            image.onerror = () => {
                image.remove();
                placeholder.hidden = false;
            };

            avatar.append(image);
            image.src = player.profileImageUrl;
        }

        return avatar;
    }

    function createConversation(item) {

        const player = item.player;

        const link = element('a', 'conversation-row');

        link.href = '/messages/roster-connections/'
            + encodeURIComponent(item.rosterConnectionId);

        const identity = element('div', 'conversation-identity');

        const title = element(
            'strong',
            'conversation-name',
            player.nickname || player.username
        );

        const preview = element(
            'span',
            'conversation-preview',
            item.lastMessage?.type === 'VIDEO'
                ? text.video
                : item.lastMessage?.content || ''
        );

        const time = element(
            'time',
            'conversation-time',
            formatTime(item.lastMessageAt)
        );

        if (item.lastMessageAt) {
            time.dateTime = item.lastMessageAt;
        }

        identity.append(title, preview);

        const meta = element('div', 'conversation-meta');
        meta.append(time);

        if (item.unreadCount > 0) {

            const badge = element(
                'span',
                'conversation-unread',
                item.unreadCount > 99
                    ? '99+'
                    : String(item.unreadCount)
            );

            meta.append(badge);

            link.classList.add('unread');
        }

        link.append(
            createAvatar(player),
            identity,
            meta
        );

        return link;
    }

    function imageKey(value) {

        if (!value) return '';

        try {
            const url = new URL(value, location.origin);

            if (url.searchParams.has('X-Amz-Signature')) {
                return url.origin + url.pathname;
            }

            return url.href;

        } catch {
            return value;
        }
    }

    function rowSignature(item) {

        return JSON.stringify([
            item.player.nickname,
            item.player.username,
            imageKey(item.player.profileImageUrl),
            item.lastMessage?.type,
            item.lastMessage?.content,
            item.lastMessageAt,
            formatTime(item.lastMessageAt),
            item.unreadCount
        ]);
    }

    function render(conversations) {

        list.querySelector('.conversation-loading-row')?.remove();

        const nextRows = new Map();

        conversations.forEach((item, index) => {

            const key = String(item.rosterConnectionId);
            const signature = rowSignature(item);
            const previous = renderedRows.get(key);

            let row;

            if (previous?.signature === signature) {

                row = previous.node;

            } else {

                row = createConversation(item);
                previous?.node.remove();
            }

            const current = list.children[index];

            if (current !== row) {
                list.insertBefore(row, current || null);
            }

            nextRows.set(key, {
                node: row,
                signature
            });
        });

        renderedRows.forEach((item, key) => {

            if (!nextRows.has(key)) {
                item.node.remove();
            }
        });

        renderedRows = nextRows;

        empty.hidden = conversations.length !== 0;
    }

    async function refresh() {

        if (loading) return;

        loading = true;

        try {

            const conversations = await api(
                '/api/me/conversations'
            );

            render(conversations);
            status.textContent = '';

        } catch (error) {

            status.textContent = error.message;

        } finally {

            list.querySelector('.conversation-loading-row')?.remove();
            list.setAttribute('aria-busy', 'false');

            loading = false;
        }
    }

    document.addEventListener('visibilitychange', () => {

        if (!document.hidden) {
            refresh();
        }
    });

    window.addEventListener('pageshow', event => {

        if (event.persisted) {
            refresh();
        }
    });

    document.addEventListener('messages:unread-count', () => {
        refresh();
    });

    refresh();

})();
