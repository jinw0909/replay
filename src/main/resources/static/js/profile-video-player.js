window.ProfileVideoPlayer = (() => {

    const text = window.portfolioMessages;
    const ui = window.ProfileVideoUI;

    const byId = id => document.getElementById(id);

    const content = byId('portfolio-video-content');
    const empty = byId('portfolio-video-empty');
    const message = byId('portfolio-videos-message');

    const slider = byId('portfolio-video-swiper');
    const slides = byId('portfolio-video-slides');

    const slideTemplate =
        byId('portfolio-video-slide-template');

    let swiper = null;
    let playbackLoading = false;
    const player = byId('portfolio-video-player');

    const categoryBar = byId('portfolio-video-categories');

    const previous = byId('portfolio-video-prev');
    const next = byId('portfolio-video-next');
    const position = byId('portfolio-video-position');

    let allVideos = [];
    let videos = [];

    let selectedCategory = null;
    let selectedIndex = -1;

    let requestId = 0;

    let ownProfile = false;
    let baseUrl = '';

    function stopPlayback() {

        ++requestId;

        playbackLoading = false;

        player.pause();
        player.hidden = true;

        if (player.hasAttribute('src')) {
            player.removeAttribute('src');
            player.load();
        }

        player.removeAttribute('poster');

        slides.querySelectorAll('.portfolio-video-poster')
            .forEach(button => {

                button.classList.remove('loading');
                button.removeAttribute('aria-busy');
            });

        message.textContent = '';
    }

    function updateSelection() {

        const selected = videos[selectedIndex];

        if (!selected) return;

        const date = (
            selected.capturedAt
            || selected.createdAt
            || ''
        ).slice(0, 10);

        byId('portfolio-video-facts').textContent = [
            date,
            ui.formatDuration(selected.durationMs)
        ].filter(Boolean).join(' · ');

        position.textContent =
            `${selectedIndex + 1} / ${videos.length}`;

        previous.disabled = videos.length <= 1;
        next.disabled = videos.length <= 1;

        slides.querySelectorAll('.portfolio-video-poster')
            .forEach(button => {

                button.tabIndex =
                    button.dataset.videoId === String(selected.videoId)
                        ? 0
                        : -1;
            });
    }

    function createSlide(video) {

        const slide = document.createElement('div');

        slide.className = 'swiper-slide';

        const button = slideTemplate.content
            .firstElementChild.cloneNode(true);

        button.dataset.videoId = String(video.videoId);

        const image = button.querySelector('img');

        if (video.thumbnailUrl) {

            image.src = video.thumbnailUrl;
            image.hidden = false;
            image.draggable = false;

            image.onerror = () => {
                image.hidden = true;
            };
        }

        button.onclick = () => playSelected(button);

        slide.append(button);

        return slide;
    }

    function initializeSwiper(initialIndex) {

        stopPlayback();

        if (swiper) {

            swiper.destroy(true, true);
            swiper = null;
        }

        slides.replaceChildren();

        for (const video of videos) {
            slides.append(createSlide(video));
        }

        selectedIndex = initialIndex;

        swiper = new Swiper(slider, {

            initialSlide: initialIndex,

            slidesPerView: 1,
            slidesPerGroup: 1,

            loop: videos.length > 1,

            allowTouchMove: videos.length > 1,
            simulateTouch: true,
            focusableElements: 'input, select, option, textarea, video, label',

            speed: 280,

            preventClicks: true,
            preventClicksPropagation: true,

            loopPreventsSliding: true,

            runCallbacksOnInit: false,

            on: {

                slideChange(instance) {

                    const index = instance.realIndex;

                    if (selectedIndex === index) return;

                    stopPlayback();

                    selectedIndex = index;

                    updateSelection();
                }
            }
        });

        selectedIndex = swiper.realIndex;

        updateSelection();
    }

    function selectCategory(category, videoId = null) {

        if (selectedCategory === category && videoId === null) {
            return;
        }

        const items = allVideos.filter(
            video => video.category === category
        );

        if (!items.length) return;

        selectedCategory = category;
        videos = items;

        const index = videoId == null
            ? 0
            : videos.findIndex(
                video => video.videoId === videoId
            );

        initializeSwiper(index >= 0 ? index : 0);

        updateCategorySelection();
    }

    function createCategoryButton(category) {

        const categoryCount = allVideos.filter(
            video => video.category === category
        ).length;

        const button = document.createElement('button');

        button.type = 'button';
        button.className = 'portfolio-category-button';
        button.dataset.category = category;

        button.disabled = categoryCount === 0;

        const label = document.createElement('span');

        label.className = 'portfolio-category-label';
        label.textContent = ui.categoryLabel(category);

        const count = document.createElement('span');

        count.className = 'portfolio-category-count';
        count.textContent = String(categoryCount);

        button.append(
            ui.createCategoryIcon(category),
            label,
            count
        );

        button.onclick = () => selectCategory(category);

        return button;
    }

    function updateCategorySelection() {

        for (const button of categoryBar.children) {

            const active =
                button.dataset.category === selectedCategory;

            button.classList.toggle('selected', active);

            button.setAttribute(
                'aria-pressed',
                String(active)
            );
        }
    }

    function renderCategories() {

        categoryBar.replaceChildren();

        for (const category of ui.categories) {

            categoryBar.append(
                createCategoryButton(category)
            );
        }

        categoryBar.hidden = false;

        updateCategorySelection();
    }

    function playbackUrl(videoId) {

        if (ownProfile) {
            return `/api/videos/${videoId}/playback`;
        }

        return `${baseUrl}/${videoId}/playback`;
    }

    async function playSelected(button) {

        const video = videos[selectedIndex];

        if (!video
            || playbackLoading
            || swiper?.animating
            || swiper?.allowClick === false
            || String(video.videoId) !== button.dataset.videoId) {

            return;
        }

        const id = ++requestId;

        playbackLoading = true;

        button.classList.add('loading');
        button.setAttribute('aria-busy', 'true');

        message.textContent = '';

        try {

            const result = await api(
                playbackUrl(video.videoId)
            );

            if (id !== requestId) return;

            if (!result.url) {
                throw new Error(text.playbackError);
            }

            if (video.thumbnailUrl) {
                player.poster = video.thumbnailUrl;
            }

            player.src = result.url;
            player.hidden = false;

            player.play().catch(() => {});

        } catch (error) {

            if (id !== requestId) return;

            stopPlayback();

            message.textContent =
                error.message || text.playbackError;

        } finally {

            if (id === requestId) {

                playbackLoading = false;

                button.classList.remove('loading');
                button.removeAttribute('aria-busy');
            }
        }
    }

    function moveSlide(direction) {

        if (!swiper
            || swiper.animating
            || videos.length <= 1) return;

        stopPlayback();

        if (direction === 'previous') {
            swiper.slidePrev();
        } else {
            swiper.slideNext();
        }
    }

    previous.onclick = () => {
        moveSlide('previous');
    };

    next.onclick = () => {
        moveSlide('next');
    };

    let videoSwipeStart = null;

    player.addEventListener('pointerdown', event => {

        if (!event.isPrimary
            || event.button !== 0
            || videos.length <= 1
            || document.fullscreenElement
            || player.webkitDisplayingFullscreen) {

            videoSwipeStart = null;
            return;
        }

        videoSwipeStart = {
            pointerId: event.pointerId,
            x: event.clientX,
            y: event.clientY
        };
    });

    player.addEventListener('pointerup', event => {

        const start = videoSwipeStart;

        videoSwipeStart = null;

        if (!start
            || start.pointerId !== event.pointerId) return;

        const dx = event.clientX - start.x;
        const dy = event.clientY - start.y;

        if (Math.abs(dx) < 50
            || Math.abs(dx) < Math.abs(dy) * 1.5) {

            return;
        }

        if (event.cancelable) {
            event.preventDefault();
        }

        moveSlide(dx < 0 ? 'next' : 'previous');
    });

    player.addEventListener('pointercancel', () => {
        videoSwipeStart = null;
    });

    player.addEventListener('error', () => {

        if (!player.getAttribute('src')) return;

        stopPlayback();

        message.textContent = text.playbackError;
    });

    window.addEventListener('pagehide', stopPlayback);

    async function initialize(options) {

        ownProfile = options.ownProfile;

        baseUrl = ownProfile
            ? '/api/me/profile/videos'
            : '/api/players/profile/'
                + encodeURIComponent(options.username)
                + '/videos';

        message.textContent = text.loading;

        try {

            allVideos = await api(baseUrl);

            selectedCategory = null;
            selectedIndex = -1;

            renderCategories();

            if (!allVideos.length) {

                content.hidden = true;
                empty.hidden = false;

                message.textContent = '';

                return;
            }

            const featured = allVideos.find(
                video => video.representative
            );

            const firstCategory = ui.categories.find(
                category => allVideos.some(
                    video => video.category === category
                )
            );

            empty.hidden = true;
            content.hidden = false;

            const category = featured?.category || firstCategory;

            selectCategory(
                category,
                featured?.videoId ?? null
            );

            message.textContent = '';

        } catch (error) {

            content.hidden = true;
            empty.hidden = true;
            categoryBar.hidden = true;

            message.textContent = error.message;
        }
    }

    return { initialize };

})();
