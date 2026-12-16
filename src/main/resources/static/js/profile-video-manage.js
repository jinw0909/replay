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

    let videos = [];
    let busy = false;

    function createCard(video) {

        const card = document.createElement('div');

        card.className = 'profile-video-manage-card';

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

        count.textContent = String(videos.length);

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

        list.querySelectorAll('button')
            .forEach(button => {
                button.disabled = value;
            });
    }

    async function loadVideos() {

        videos = await api(baseUrl);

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

    initialize();

})();
