const sharedText = window.sharedVideoMessages;

const sharedGrid =
    document.getElementById('shared-video-grid');

const sharedMessage =
    document.getElementById('shared-video-message');

const sharedEmptyState =
    document.getElementById('shared-empty-state');

const sharedLoadMore =
    document.getElementById('shared-load-more');

const PAGE_SIZE = 20;

let nextPage = 0;
let loading = false;

async function loadSharedVideos() {

    if (loading) return;

    loading = true;

    sharedLoadMore.disabled = true;

    sharedMessage.textContent = sharedText.loading;

    try {

        const result = await api(
            `/api/videos/shared?page=${nextPage}&size=${PAGE_SIZE}`
        );

        for (const video of result.items) {

            const card = createVideoCard(
                video,
                sharedText,
                true
            );

            card.querySelector('.video-card-open').onclick = () => {

                window.location.assign(
                    `/videos/${video.id}?source=shared`
                );
            };

            sharedGrid.append(card);
        }

        nextPage++;

        sharedEmptyState.hidden =
            result.totalElements > 0;

        sharedLoadMore.hidden = !result.hasNext;

        sharedMessage.textContent = '';

    } catch (error) {

        sharedMessage.textContent = error.message;

    } finally {

        loading = false;

        sharedLoadMore.disabled = false;
    }
}

sharedLoadMore.onclick = loadSharedVideos;

window.addEventListener('pageshow', event => {

    if (event.persisted) {
        window.location.reload();
    }
});

loadSharedVideos();