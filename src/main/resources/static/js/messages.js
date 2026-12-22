(() => {

    const text = window.messageListText;
    const list = document.getElementById('conversation-list');
    const status = document.getElementById('messages-status');
    const empty = document.getElementById('conversation-empty');

    let loading = false;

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

        link.href = '/messages/connections/'
            + encodeURIComponent(item.connectionId);

        const identity = element('div', 'conversation-identity');

        const title = element(
            'strong',
            'conversation-name',
            player.nickname || player.username
        );

        const preview = element(
            'span',
            'conversation-preview',
            item.lastMessage?.content || ''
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

    function render(conversations) {

        list.replaceChildren();

        conversations.forEach(item => {
            list.append(createConversation(item));
        });

        empty.hidden = conversations.length !== 0;
    }

    async function refresh(initial = false) {

        if (loading) return;

        loading = true;

        if (initial) {
            status.textContent = text.loading;
        }

        try {

            const conversations = await api(
                '/api/me/conversations'
            );

            render(conversations);
            status.textContent = '';

        } catch (error) {

            status.textContent = error.message;

        } finally {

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

    refresh(true);

})();
