(() => {

    const page = document.querySelector('.public-profile-page');
    const panel = document.getElementById('profile-relationship');

    if (!page) return;

    const backLink = page.querySelector('.public-profile-back');

    backLink?.addEventListener('click', event => {

        if (event.button !== 0
            || event.ctrlKey
            || event.metaKey
            || event.shiftKey
            || event.altKey) return;

        const from = new URLSearchParams(location.search).get('from');

        if (from !== 'players' || !document.referrer) return;

        const previous = new URL(document.referrer);

        if (previous.origin !== location.origin
            || previous.pathname !== '/players'
            || history.length <= 1) return;

        event.preventDefault();
        history.back();
    });

    if (!panel) return;

    const username = page.dataset.username;
    const messages = window.playerProfileMessages;

    const badge = document.getElementById('profile-relationship-badge');

    const status = document.getElementById('profile-relationship-status');
    const addButton = document.getElementById('profile-player-add');
    const cancelButton = document.getElementById('profile-player-cancel');
    const messageLink = document.getElementById('profile-message-link');
    const requestLink = document.getElementById('profile-player-request');
    const errorMessage = document.getElementById('profile-relationship-error');

    const relationshipApi =
        '/api/me/players/'
        + encodeURIComponent(username)
        + '/relationship';

    let relationship = null;
    let busy = false;

    function showError(message = '') {
        errorMessage.textContent = message;
        errorMessage.hidden = !message;
    }

    function showStatus(message) {
        status.textContent = message;
        status.hidden = false;
    }

    function showBadge(text, coaching = false) {

        badge.textContent = text;
        badge.classList.toggle('coaching', coaching);
        badge.hidden = false;

    }

    function render() {

        badge.hidden = true;

        panel.hidden = !relationship || relationship.self;

        status.hidden = true;
        addButton.hidden = true;
        cancelButton.hidden = true;
        requestLink.hidden = true;
        messageLink.hidden = true;

        if (panel.hidden) return;

        switch (relationship.rosterConnectionState) {

            case 'NONE':
                addButton.hidden = false;
                break;

            case 'SENT':
                showStatus(messages.pending);
                cancelButton.hidden = !relationship.rosterRequestId;
                break;

            case 'RECEIVED':
                showStatus(messages.received);
                requestLink.hidden = false;
                break;

            case 'CONNECTED':

                messageLink.href =
                    '/messages/roster-connections/'
                    + encodeURIComponent(relationship.rosterConnectionId)
                    + '?from=profile';

                messageLink.hidden = false;

                switch (relationship.coachingState) {

                    case 'COACH':
                        showBadge(messages.coach, true);
                        break;

                    case 'STUDENT':
                        showBadge(messages.student, true);
                        break;

                    default:
                        showBadge(messages.connected);
                }

                break;
        }
    }

    async function refresh() {

        relationship = await api(relationshipApi);
        render();
    }

    async function run(action) {

        if (busy) return;

        busy = true;
        addButton.disabled = true;
        cancelButton.disabled = true;

        showError();

        try {

            await action();

        } catch (error) {

            panel.hidden = false;
            showError(error.message);

        } finally {

            busy = false;
            addButton.disabled = false;
            cancelButton.disabled = false;
        }
    }

    addButton.addEventListener('click', () => {

        if (relationship?.rosterConnectionState !== 'NONE') return;

        run(async () => {

            const request = await api('/api/me/roster/requests', {
                method: 'POST',
                body: JSON.stringify({
                    recipientId: relationship.playerId
                })
            });

            relationship.rosterConnectionState = 'SENT';
            relationship.rosterRequestId = request.requestId;
            render();

            await refresh();
        });
    });

    cancelButton.addEventListener('click', () => {

        if (relationship?.rosterConnectionState !== 'SENT'
            || !relationship.rosterRequestId) return;

        run(async () => {

            await api(
                '/api/me/roster/requests/'
                    + relationship.rosterRequestId,
                { method: 'DELETE' }
            );

            relationship.rosterConnectionState = 'NONE';
            relationship.rosterRequestId = null;

            render();
            await refresh();
        });
    });

    document.addEventListener('visibilitychange', () => {

        if (!document.hidden) {
            run(refresh);
        }
    });

    run(refresh);

})();
