(() => {

    const badge = document.getElementById('messages-nav-badge');

    if (!badge) return;

    let revision = 0;
    let previousCount = null;

    function render(count) {

        const value = Number(count);

        if (!Number.isInteger(value) || value < 0) return;
        if (value === previousCount) return;

        previousCount = value;

        badge.hidden = value === 0;
        badge.textContent = value > 99 ? '99+' : String(value);

        document.dispatchEvent(
            new CustomEvent('messages:unread-count', {
                detail: { count: value }
            })
        );
    }

    async function refresh() {

        const current = ++revision;

        try {

            const response = await fetch(
                '/api/me/conversations/unread-count',
                {
                    credentials: 'same-origin',
                    cache: 'no-store'
                }
            );

            if (!response.ok) return;

            const data = await response.json();

            if (current !== revision) return;

            render(data.count);

        } catch (error) {

            console.warn('Message badge refresh failed', error);
        }
    }

    document.addEventListener(
        'messages:unread-changed',
        refresh
    );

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

    window.setInterval(() => {

        if (!document.hidden) {
            refresh();
        }

    }, 10000);

    refresh();

})();
