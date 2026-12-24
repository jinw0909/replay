(() => {

    const page = document.querySelector('.message-video-picker-page');
    const rosterConnectionId = page.dataset.rosterConnectionId;

    const ui = window.ProfileVideoUI;
    const text = window.messagePickerText;

    const $ = id => document.getElementById(id);

    const list = $('message-picker-list');
    const category = $('message-picker-category');
    const favorite = $('message-picker-favorite');
    const status = $('message-picker-status');
    const more = $('message-picker-more');
    const sendButton = $('message-picker-send');

    const connectionApi = '/api/me/conversations/roster-connections/'
        + encodeURIComponent(rosterConnectionId);

    const chatUrl = '/messages/roster-connections/'
        + encodeURIComponent(rosterConnectionId);

    const backButton = $('message-picker-back');

    const pickerStorageKey =
        'replay.chatPicker.' + rosterConnectionId;

    const returnToken = new URLSearchParams(
        location.search
    ).get('returnToken');

    function readPickerSession() {

        try {
            return JSON.parse(
                sessionStorage.getItem(pickerStorageKey)
            );
        } catch {
            return null;
        }
    }

    const previous = new URL(
        document.referrer || location.href
    );

    const openedFromChat = Boolean(
        returnToken
        && readPickerSession()?.token === returnToken
        && history.length > 1
        && (
            history.state?.chatPickerToken === returnToken

            || (
                previous.origin === location.origin
                && previous.pathname === chatUrl
            )
        )
    );

    if (openedFromChat) {

        history.replaceState({
            ...history.state,
            chatPickerToken: returnToken
        }, '');
    }

    backButton.addEventListener('click', event => {

        if (sending) {

            event.preventDefault();
            return;
        }

        if (openedFromChat
            && event.button === 0
            && !event.ctrlKey
            && !event.metaKey
            && !event.shiftKey
            && !event.altKey) {

            event.preventDefault();
            history.back();
        }
    });

    let selectedId = null;
    let nextPage = 0;
    let hasMore = false;
    let initialized = false;
    let canSend = false;
    let loading = false;
    let sending = false;

    function updateControls() {

        const disabled = !initialized
            || !canSend
            || loading
            || sending;

        category.disabled = disabled;
        favorite.disabled = disabled;
        more.disabled = disabled;
        more.hidden = !hasMore;

        sendButton.disabled = disabled || selectedId === null;

        backButton.setAttribute(
            'aria-disabled',
            String(sending)
        );

        list.querySelectorAll('.video-picker-choice')
            .forEach(button => {

                button.disabled = disabled;

                button.setAttribute(
                    'aria-pressed',
                    String(button.dataset.videoId === String(selectedId))
                );
            });
    }

    function createCard(video) {

        return ui.createPickerCard(video, {

            label: text.select,

            onSelect: () => {

                if (loading || sending || !canSend) return;

                selectedId = selectedId === video.id
                    ? null
                    : video.id;

                updateControls();
            }
        });
    }

    async function loadVideos(reset = false) {

        if (loading || sending || !initialized) return;

        loading = true;

        if (reset) {
            selectedId = null;
            nextPage = 0;
        }

        updateControls();

        status.textContent = '';

        list.setAttribute('aria-busy', 'true');

        try {

            const params = new URLSearchParams({
                page: String(nextPage),
                size: '20',
                favorite: String(favorite.checked)
            });

            if (category.value === 'UNSORTED') {
                params.set('unsorted', 'true');
            } else if (category.value) {
                params.set('category', category.value);
            }

            const result = await api(`/api/videos?${params}`);

            const fragment = document.createDocumentFragment();

            for (const video of result.items) {
                fragment.append(createCard(video));
            }

            if (reset) {
                list.replaceChildren(fragment);
            } else {
                list.append(fragment);
            }

            nextPage = result.page + 1;
            hasMore = result.hasNext;

            if (!list.childElementCount) {
                status.textContent = text.empty;
            }

        } catch (error) {

            if (reset) {
                list.replaceChildren();
                hasMore = false;
            }

            status.textContent = error.message;

        } finally {

            loading = false;

            list.setAttribute('aria-busy', 'false');
            updateControls();
        }
    }

    category.onchange = () => loadVideos(true);
    favorite.onchange = () => loadVideos(true);
    more.onclick = () => loadVideos();

    sendButton.onclick = async () => {

        if (sending || loading || !canSend
            || selectedId === null) return;

        sending = true;
        status.textContent = '';
        updateControls();

        try {

            await api(`${connectionApi}/videos`, {
                method: 'POST',
                body: JSON.stringify({
                    videoId: selectedId
                })
            });

        } catch (error) {

            status.textContent = error.message;

            sending = false;
            updateControls();
            return;
        }

        if (openedFromChat) {

            try {

                sessionStorage.setItem(
                    pickerStorageKey,
                    JSON.stringify({
                        token: returnToken,
                        sent: true
                    })
                );

                history.back();
                return;

            } catch {}
        }

        window.location.replace(chatUrl);
    };

    async function initialize() {

        updateControls();

        try {

            const [context, categories] = await Promise.all([
                api(connectionApi),
                api('/api/categories')
            ]);

            canSend = context.canSend === true;

            $('message-picker-recipient').textContent =
                text.recipient + ': '
                + (context.player.nickname || context.player.username);

            if (!canSend) {

                status.textContent = text.readonly;
                return;
            }

            for (const item of categories) {

                if (item.active === false || !item.code) continue;

                const option = document.createElement('option');

                option.value = item.code;
                option.textContent = item.name || item.code;

                category.append(option);
            }

            initialized = true;

            await loadVideos(true);

        } catch (error) {

            status.textContent = error.message;

        } finally {

            updateControls();
        }
    }

    initialize();

})();
