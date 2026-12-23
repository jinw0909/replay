(() => {

    const page = document.querySelector('.message-video-page');

    const player = document.getElementById('message-video-player');
    const status = document.getElementById('message-video-status');
    const back = document.getElementById('message-video-back');

    const conversationId = page.dataset.conversationId;
    const messageId = page.dataset.messageId;

    back.addEventListener('click', event => {

        if (event.button !== 0
            || event.ctrlKey
            || event.metaKey
            || event.shiftKey
            || event.altKey
            || !document.referrer) return;

        const previous = new URL(document.referrer);

        if (previous.origin === location.origin
            && previous.pathname === new URL(back.href).pathname
            && history.length > 1) {

            event.preventDefault();
            history.back();
        }
    });

    player.addEventListener('loadedmetadata', () => {

        if (player.videoWidth && player.videoHeight) {

            player.style.setProperty(
                '--message-video-ratio',
                String(player.videoWidth / player.videoHeight)
            );
        }
    });

    player.addEventListener('error', () => {
        status.textContent = window.messageVideoText.unavailable;
    });

    async function initialize() {

        try {

            const result = await api(
                '/api/me/conversations/'
                + encodeURIComponent(conversationId)
                + '/messages/'
                + encodeURIComponent(messageId)
                + '/video/playback'
            );

            if (!result.url) {
                throw new Error(window.messageVideoText.unavailable);
            }

            player.src = result.url;

        } catch (error) {

            status.textContent = error.message;
        }
    }

    initialize();

})();
