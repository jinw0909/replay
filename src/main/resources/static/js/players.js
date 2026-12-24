(() => {

    const API = '/api/me/roster';
    const REQUESTS_API = `${API}/requests`;

    const COACHING_API = '/api/me/coaching';
    const COACHING_REQUESTS_API = `${COACHING_API}/requests`;

    const messages = window.playersMessages;
    const manage = messages.manage;
    const $ = id => document.getElementById(id);

    const controls = $('connection-controls');
    const searchInput = $('players-search-input');
    const searchResults = $('players-search-results');

    let coaching = { learning: null, teaching: [] };
    let coachingReceived = [];
    let coachingSent = [];

    let connections = [];
    let received = [];
    let sent = [];
    let searchedPlayers = null;
    let searchKeyword = '';
    let navigatingToProfile = false;
    let busy = false;
    let lastSnapshot = null;

    function element(tag, className = '', text = '') {

        const node = document.createElement(tag);

        node.className = className;
        node.textContent = text;

        return node;
    }

    function button(text, action, primary = false) {

        const node = element(
            'button',
            primary
                ? 'connection-primary-button'
                : 'connection-secondary-button',
            text
        );

        node.type = 'button';
        node.addEventListener('click', action);

        return node;
    }

    function showMessage(text = '', type = '') {

        const node = $('players-message');

        node.textContent = text;

        node.classList.toggle('error', type === 'error');
        node.classList.toggle('success', type === 'success');
    }

    async function run(action) {

        if (busy) return;

        busy = true;
        controls.disabled = true;

        try {

            await action();

        } catch (error) {

            showMessage(error.message, 'error');

            if (lastSnapshot === null) {
                document.querySelector('.player-loading-row')?.remove();
                controls.setAttribute('aria-busy', 'false');
            }

        } finally {

            busy = false;
            controls.disabled = false;
        }
    }

    function playerId(player) {
        return String(player.playerId ?? player.id);
    }

    function playerRow(
        player,
        actions = [],
        requestRow = false
    ) {

        const row = element(
            'div',
            'connection-person'
        );

        if (requestRow) {
            row.classList.add('player-request-row');
        }

        const link = element(
            'a',
            'player-profile-link'
        );

        link.href = '/players/'
            + encodeURIComponent(player.username) + '?from=players';

        link.addEventListener('click', event => {

            if (event.button !== 0
                || event.ctrlKey
                || event.metaKey
                || event.shiftKey
                || event.altKey) return;

            savePageState();
            navigatingToProfile = true;
        });

        const nickname = player.nickname || player.username;

        const avatar = element(
            'div',
            'connection-avatar'
        );

        const initial = element(
            'span',
            '',
            Array.from(nickname)[0]?.toUpperCase() || '?'
        );

        avatar.append(initial);

        if (player.profileImageUrl) {

            const image = document.createElement('img');

            image.alt = '';
            image.hidden = true;

            image.onload = () => {
                initial.hidden = true;
                image.hidden = false;
            };

            image.onerror = () => {
                image.remove();
                initial.hidden = false;
            };

            avatar.append(image);
            image.src = player.profileImageUrl;
        }

        const identity = element(
            'div',
            'roster-connection-identity'
        );

        identity.append(
            element('strong', '', nickname),
            element('span', '', '@' + player.username)
        );

        link.append(avatar, identity);

        if (!actions.length) {

            const chevron = element(
                'span',
                'player-chevron',
                '›'
            );

            chevron.setAttribute('aria-hidden', 'true');

            link.append(chevron);
        }

        row.append(link);

        if (actions.length) {

            const actionRow = element(
                'div',
                'player-actions'
            );

            actionRow.append(...actions);
            row.append(actionRow);
        }

        return row;
    }

    function managedPlayerRow(connection) {

        const id = connection.rosterConnectionId;

        const learning =
            coaching.learning?.rosterConnectionId === id
                ? coaching.learning
                : null;

        const teaching = coaching.teaching.find(
            item => item.rosterConnectionId === id
        );

        const outgoing = coachingSent.find(
            item => item.rosterConnectionId === id
        );

        const incoming = coachingReceived.find(
            item => item.rosterConnectionId === id
        );

        const relationship = learning || teaching;

        const details = element('details', 'player-management');
        const summary = element('summary', '', '⋯');
        const panel = element('div', 'player-management-menu');

        summary.setAttribute('aria-label', manage.title);
        details.append(summary, panel);

        function execute(url, options) {

            details.open = false;

            run(async () => {

                showMessage();
                await api(url, options);
                await refresh();
            });
        }

        function menuButton(text, action, danger = false) {

            const node = element(
                'button',
                danger ? 'danger' : '',
                text
            );

            node.type = 'button';
            node.addEventListener('click', action);

            return node;
        }

        function confirmAction(text, action) {

            panel.replaceChildren(
                element(
                    'p',
                    'player-management-confirmation',
                    text
                ),
                menuButton(manage.confirm, action, true),
                menuButton(manage.back, renderMenu)
            );
        }

        function renderMenu() {

            panel.replaceChildren();

            if (relationship) {

                panel.append(menuButton(
                    manage.end,
                    () => confirmAction(
                        manage.endConfirm,
                        () => execute(
                            `${COACHING_API}/${relationship.relationshipId}`,
                            { method: 'DELETE' }
                        )
                    )
                ));

            } else if (outgoing) {

                panel.append(menuButton(
                    manage.cancel,
                    () => execute(
                        `${COACHING_REQUESTS_API}/${outgoing.requestId}`,
                        { method: 'DELETE' }
                    )
                ));

            } else if (!incoming && !coaching.learning) {

                panel.append(menuButton(
                    manage.inviteCoach,
                    () => execute(
                        COACHING_REQUESTS_API,
                        {
                            method: 'POST',
                            body: JSON.stringify({
                                rosterConnectionId: id,
                                type: 'INVITE_COACH'
                            })
                        }
                    )
                ));
            }

            panel.append(menuButton(
                manage.remove,
                () => confirmAction(
                    manage.removeConfirm,
                    () => execute(
                        `${API}/${id}`,
                        { method: 'DELETE' }
                    )
                ),
                true
            ));
        }

        renderMenu();

        details.addEventListener('toggle', () => {

            if (!details.open) {

                renderMenu();
                return;
            }

            document.querySelectorAll(
                '.player-management[open]'
            ).forEach(other => {

                if (other !== details) {
                    other.open = false;
                }
            });
        });

        const row = playerRow(
            connection.player,
            [details]
        );

        const identity = row.querySelector(
            '.roster-connection-identity'
        );

        const label = learning
            ? manage.coach
            : teaching
                ? manage.student
                : outgoing
                    ? manage.pending
                    : incoming
                        ? manage.received
                        : null;

        if (label) {

            identity.append(element(
                'span',
                relationship ? 'player-role' : '',
                label
            ));
        }

        return row;
    }

    document.addEventListener('click', event => {

        document.querySelectorAll(
            '.player-management[open]'
        ).forEach(details => {

            if (!event.composedPath().includes(details)) {
                details.open = false;
            }
        });
    });

    function renderConnections() {

        const container = $('players-connection-list');

        container.replaceChildren();

        if (!connections.length) {

            container.append(
                element('p', 'connection-empty', messages.empty)
            );

            return;
        }

        connections.forEach(connection => {

            container.append(
                managedPlayerRow(connection)
            );
        });
    }

    function renderRequests(incoming) {

        const panel = $(incoming
            ? 'players-received-panel'
            : 'players-sent-panel'
        );

        const container = $(incoming
            ? 'players-received-list'
            : 'players-sent-list'
        );

        const playerRequests = incoming ? received : sent;
        const coachRequests = incoming ? coachingReceived : coachingSent;

        const requests = [
            ...playerRequests.map(request => ({
                request,
                coaching: false
            })),
            ...coachRequests.map(request => ({
                request,
                coaching: true
            }))
        ].sort((a, b) =>
            String(b.request.createdAt)
                .localeCompare(String(a.request.createdAt))
        );

        container.replaceChildren();
        panel.hidden = requests.length === 0;

        requests.forEach(item => {

            const request = item.request;

            const requestApi = item.coaching
                ? COACHING_REQUESTS_API
                : REQUESTS_API;

            let player = incoming
                ? request.sender
                : request.recipient;

            if (item.coaching) {

                const connection = connections.find(
                    connection =>
                        connection.rosterConnectionId === request.rosterConnectionId
                );

                player = connection?.player || player;
            }

            const actions = [];

            if (incoming) {

                actions.push(button(
                    messages.reject,
                    () => resolveRequest(
                        request.requestId,
                        'reject',
                        requestApi
                    )
                ));

                if (!item.coaching || request.type === 'INVITE_COACH') {

                    actions.push(button(
                        messages.accept,
                        () => resolveRequest(
                            request.requestId,
                            'accept',
                            requestApi
                        ),
                        true
                    ));
                }

            } else {

                actions.push(button(
                    messages.cancel,
                    () => cancelRequest(
                        request.requestId,
                        requestApi
                    )
                ));
            }

            const row = playerRow(
                player,
                actions,
                incoming
            );

            row.querySelector('.roster-connection-identity').append(
                element(
                    'span',
                    '',
                    item.coaching
                        ? messages.coachRequest
                        : messages.playerRequest
                )
            );

            container.append(row);
        });
    }

    function renderReceived() {
        renderRequests(true);
    }

    function renderSent() {
        renderRequests(false);
    }

    function renderSearch() {

        searchResults.replaceChildren();

        searchResults.hidden = searchedPlayers === null;

        if (searchedPlayers === null) return;

        if (!searchedPlayers.length) {

            searchResults.append(
                element(
                    'p',
                    'connection-empty',
                    messages.searchEmpty
                )
            );

            return;
        }

        const connectedIds = new Set(
            connections.map(item => playerId(item.player))
        );

        const sentIds = new Set(
            sent.map(item => playerId(item.recipient))
        );

        const receivedIds = new Set(
            received.map(item => playerId(item.sender))
        );

        searchedPlayers.forEach(player => {

            const id = playerId(player);

            let action;

            if (connectedIds.has(id)) {

                action = element(
                    'span',
                    'player-status',
                    messages.connected
                );

            } else if (sentIds.has(id)) {

                action = element(
                    'span',
                    'player-status',
                    messages.pendingSent
                );

            } else if (receivedIds.has(id)) {

                action = element(
                    'span',
                    'player-status',
                    messages.pendingReceived
                );

            } else {

                action = button(
                    messages.connect,
                    () => requestConnection(id),
                    true
                );
            }

            searchResults.append(
                playerRow(player, [action], false)
            );
        });
    }

    async function refresh() {

        [
            connections,
            received,
            sent,
            coaching,
            coachingReceived,
            coachingSent
        ] = await Promise.all([
            api(API),
            api(`${REQUESTS_API}/received`),
            api(`${REQUESTS_API}/sent`),
            api(COACHING_API),
            api(`${COACHING_REQUESTS_API}/received`),
            api(`${COACHING_REQUESTS_API}/sent`)
        ]);

        const snapshot = JSON.stringify([
            connections,
            received,
            sent,
            coaching,
            coachingReceived,
            coachingSent
        ]);

        if (snapshot !== lastSnapshot) {
            renderConnections();
            renderReceived();
            renderSent();
            renderSearch();

            lastSnapshot = snapshot;
        }

        controls.setAttribute('aria-busy', 'false');

        document.dispatchEvent(
            new CustomEvent('players:request-count', {
                detail: {
                    count: received.length + coachingReceived.length
                }
            })
        );
    }

    async function search(keyword) {

        searchedPlayers = await api(
            '/api/players/search?username='
                + encodeURIComponent(keyword)
        );

        searchKeyword = keyword;
        renderSearch();
    }

    function savePageState() {

        history.replaceState({
            ...history.state,
            playersPage: {
                input: searchInput.value,
                keyword: searchKeyword,
                scrollY: window.scrollY,
                contentScroll: document.querySelector('.app-content')?.scrollTop || 0,
                sentOpen: $('players-sent-panel')
                    .querySelector('details').open
            }
        }, '');

        history.scrollRestoration = 'manual';
    }

    async function restorePage() {

        const state = history.state?.playersPage;

        await refresh();

        if (!state) {
            showMessage();
            return;
        }

        searchInput.value = state.input || '';

        if (state.keyword) {
            await search(state.keyword);
        }

        $('players-sent-panel')
            .querySelector('details').open = Boolean(state.sentOpen);

        showMessage();

        requestAnimationFrame(() => {

            requestAnimationFrame(() => {

                window.scrollTo(0, state.scrollY || 0);

                const content = document.querySelector('.app-content');

                if (content) {
                    content.scrollTop = state.contentScroll || 0;
                }
            });
        });
    }

    $('players-search-form')
        .addEventListener('submit', event => {

            event.preventDefault();

            const keyword = searchInput.value.trim();

            if (keyword.length < 2) return;

            run(async () => {

                showMessage();

                await search(keyword);
            });
        });

    searchInput.addEventListener('input', () => {

        if (!searchInput.value.trim()) {

            searchedPlayers = null;
            searchKeyword = '';
            renderSearch();
        }
    });

    function requestConnection(recipientId) {

        run(async () => {

            await api(REQUESTS_API, {
                method: 'POST',
                body: JSON.stringify({ recipientId })
            });

            showMessage(messages.requestSent, 'success');

            await refresh();
        });
    }

    function resolveRequest(requestId, action, requestApi = REQUESTS_API) {

        run(async () => {

            await api(
                `${requestApi}/${requestId}/${action}`,
                { method: 'POST' }
            );

            showMessage(
                action === 'accept'
                    ? (
                        requestApi === COACHING_REQUESTS_API
                            ? messages.coachingAccepted
                            : messages.accepted
                    )
                    : messages.rejected,
                'success'
            );

            await refresh();
        });
    }

    function cancelRequest(requestId, requestApi = REQUESTS_API) {

        run(async () => {

            await api(
                `${requestApi}/${requestId}`,
                { method: 'DELETE' }
            );

            showMessage(messages.canceled, 'success');

            await refresh();
        });
    }

    document.addEventListener('visibilitychange', () => {

        if (!document.hidden && !busy && !navigatingToProfile) {
            run(refresh);
        }
    });

    window.addEventListener('pageshow', event => {

        navigatingToProfile = false;

        if (event.persisted) {
            run(restorePage);
        }
    });

    run(restorePage);

})();
