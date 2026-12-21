window.ProfileVideoNavigation = (() => {

    const storageKey = 'replay.profileVideoNavigation';

    const paths = {
        'profile-manage': '/profile/videos',
        'profile-select': '/profile/videos/select'
    };

    function isProfileSource(source) {
        return Object.hasOwn(paths, source);
    }

    function readStored() {
        try {
            return JSON.parse(sessionStorage.getItem(storageKey));
        } catch (error) {
            return null;
        }
    }

    function returnUrl(source, category, token = null) {

        if (!isProfileSource(source)) return null;

        const params = new URLSearchParams();

        if (category) {
            params.set('profileCategory', category);
        }

        if (token) {
            params.set('returnNav', token);
        }

        const query = params.toString();

        return paths[source] + (query ? `?${query}` : '');
    }

    function open(videoId, source, state) {

        if (!isProfileSource(source)) return;

        const token = crypto.randomUUID();

        const saved = {
            ...state,
            token,
            source,
            videoId: String(videoId)
        };

        sessionStorage.setItem(
            storageKey,
            JSON.stringify(saved)
        );

        history.replaceState(
            history.state,
            '',
            returnUrl(source, state.profileCategory, token)
        );

        const params = new URLSearchParams({
            source,
            nav: token
        });

        if (state.profileCategory) {
            params.set('profileCategory', state.profileCategory);
        }

        window.location.assign(
            `/videos/${videoId}?${params}`
        );
    }

    function detailReturnUrl() {

        const params = new URLSearchParams(window.location.search);
        const source = params.get('source');

        if (!isProfileSource(source)) return null;

        const category = params.get('profileCategory');
        const token = params.get('nav');
        const saved = readStored();

        const currentVideoId =
            window.location.pathname.split('/').pop();

        const valid = saved
            && saved.token === token
            && saved.source === source
            && saved.videoId === currentVideoId
            && (saved.profileCategory || null) === category;

        return returnUrl(
            source,
            category,
            valid ? token : null
        );
    }

    function readReturn(source) {

        const params = new URLSearchParams(window.location.search);
        const token = params.get('returnNav');

        if (!token) return null;

        const saved = readStored();

        if (!saved
            || saved.source !== source
            || saved.token !== token
            || (saved.profileCategory || null)
                !== params.get('profileCategory')) {

            return null;
        }

        return saved;
    }

    function clearReturn() {

        const url = new URL(window.location.href);

        url.searchParams.delete('returnNav');

        history.replaceState(
            history.state,
            '',
            url
        );
    }

    function scrollContainer(element) {

        let parent = element.parentElement;

        while (parent && parent !== document.body) {

            const style = getComputedStyle(parent);

            if (['auto', 'scroll', 'overlay'].includes(style.overflowY)
                && parent.scrollHeight > parent.clientHeight) {

                return parent;
            }

            parent = parent.parentElement;
        }

        return document.scrollingElement;
    }

    function scrollPosition(element) {
        return scrollContainer(element).scrollTop;
    }

    function restoreScroll(element, saved) {

        history.scrollRestoration = 'manual';

        requestAnimationFrame(() => {

            scrollContainer(element).scrollTo({
                top: saved.scrollY || 0,
                behavior: 'instant'
            });
        });
    }

    function thumbnail(ui, video, source, getState, canOpen) {

        const original = ui.createThumbnail(video);
        const id = video.videoId ?? video.id;

        const link = document.createElement('a');

        link.className = original.className + ' profile-video-detail-link';

        link.setAttribute(
            'aria-label',
            window.profileVideoMessages.openDetail
        );

        link.append(...original.childNodes);

        function detailUrl() {

            const state = getState();
            const params = new URLSearchParams({ source });

            if (state.profileCategory) {
                params.set('profileCategory', state.profileCategory);
            }

            return `/videos/${id}?${params}`;
        }

        link.href = detailUrl();

        link.addEventListener('click', event => {

            if (!canOpen()) {
                event.preventDefault();
                return;
            }

            link.href = detailUrl();

            if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) {
                return;
            }

            event.preventDefault();

            try {
                open(id, source, getState());
            } catch (error) {
                console.warn(error);
                window.location.assign(link.href);
            }
        });

        return link;
    }

    return {
        thumbnail,
        scrollPosition,
        restoreScroll,
        open,
        detailReturnUrl,
        readReturn,
        clearReturn
    };

})();
