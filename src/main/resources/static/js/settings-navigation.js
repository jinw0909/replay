(() => {

    const storageKey = 'replay.settings.returnUrl';

    const settingsButton = document.querySelector(
        '.header-settings-button'
    );

    const backButton = document.getElementById(
        'settings-back'
    );

    function isSettingsPath(path) {

        return path === '/settings'
            || path.startsWith('/settings/')
            || /^\/profile\/(password|google)(\/|$)/.test(path);
    }

    function getSafeReturnUrl(value) {

        if (!value) return '/';

        try {

            const url = new URL(
                value,
                window.location.origin
            );

            if (url.origin !== window.location.origin
                || isSettingsPath(url.pathname)) {

                return '/';
            }

            return url.pathname
                + url.search
                + url.hash;

        } catch (error) {

            return '/';
        }
    }

    settingsButton?.addEventListener('click', () => {

        if (isSettingsPath(window.location.pathname)) {
            return;
        }

        try {

            sessionStorage.setItem(
                storageKey,
                window.location.href
            );

        } catch (error) {
            console.warn(error);
        }
    });

    if (backButton) {

        try {

            backButton.href = getSafeReturnUrl(
                sessionStorage.getItem(storageKey)
            );

        } catch (error) {

            backButton.href = '/';
        }

        backButton.addEventListener('click', () => {

            try {
                sessionStorage.removeItem(storageKey);
            } catch (error) {
                console.warn(error);
            }
        });
    }

})();
