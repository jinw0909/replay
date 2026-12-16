(() => {

    const text = window.portfolioMessages;

    const byId = id => document.getElementById(id);

    const page = document.querySelector('.portfolio-page');

    const ownProfile =
        page.dataset.profileMode === 'owner';

    const username = page.dataset.username;

    const content = byId('portfolio-content');
    const message = byId('portfolio-message');

    const profileUrl = ownProfile
        ? '/api/me/profile'
        : '/api/users/profile/'
            + encodeURIComponent(username);

    function setValue(id, value) {

        const element = byId(id);

        const empty =
            value == null
            || String(value).trim() === '';

        element.textContent = empty
            ? text.unset
            : value;

        element.classList.toggle(
            'public-profile-unset',
            empty
        );
    }

    function renderImage(url) {

        const image = byId('portfolio-image');

        const placeholder =
            byId('portfolio-avatar-placeholder');

        image.hidden = true;
        placeholder.hidden = false;

        if (!url) {

            image.removeAttribute('src');

            return;
        }

        image.onload = () => {

            image.hidden = false;
            placeholder.hidden = true;
        };

        image.onerror = () => {

            image.hidden = true;
            placeholder.hidden = false;
        };

        image.src = url;
    }

    function renderExperience(value) {

        const element = byId('portfolio-experience');

        element.hidden = true;

        if (!value) return;

        const start = new Date(
            `${value.slice(0, 10)}T00:00:00`
        );

        const today = new Date();

        if (Number.isNaN(start.getTime())
            || start > today) return;

        let months =
            (today.getFullYear() - start.getFullYear()) * 12
            + today.getMonth()
            - start.getMonth();

        if (today.getDate() < start.getDate()) {
            months--;
        }

        months = Math.max(0, months);

        const years = Math.floor(months / 12);

        const remainingMonths = months % 12;

        const parts = [];

        if (years > 0) {

            parts.push(
                text.years.replace('{0}', String(years))
            );
        }

        if (remainingMonths > 0) {

            parts.push(
                text.months.replace(
                    '{0}',
                    String(remainingMonths)
                )
            );
        }

        element.textContent =
            parts.join(' ') || text.beginner;

        element.hidden = false;
    }

    function renderProfile(profile) {

        setValue(
            'portfolio-nickname',
            profile.nickname
        );

        setValue(
            'portfolio-username',
            '@' + profile.username
        );

        const bio = byId('portfolio-bio');

        bio.textContent = profile.bio || '';

        bio.hidden = !bio.textContent.trim();

        renderImage(profile.profileImageUrl);

        renderExperience(profile.tennisStartedAt);

        setValue(
            'portfolio-tennis-started-at',
            profile.tennisStartedAt
        );

        setValue(
            'portfolio-dominant-hand',
            text.hands[profile.dominantHand]
        );

        setValue(
            'portfolio-forehand-grip',
            text.grips[profile.forehandGrip]
        );

        setValue(
            'portfolio-backhand-type',
            text.backhands[profile.backhandType]
        );

        setValue(
            'portfolio-play-style',
            profile.playStyle
        );

        if (ownProfile) {

            const preview = byId('portfolio-preview');

            preview.href = '/profile/preview';

            preview.hidden = false;
        }
    }

    async function initialize() {

        message.textContent = text.loading;

        try {

            const profile = await api(profileUrl);

            renderProfile(profile);

            content.hidden = false;

            message.textContent = '';

            await window.ProfileVideoPlayer.initialize({
                ownProfile,
                username: profile.username
            });

        } catch (error) {

            message.textContent = error.message;
        }
    }

    initialize();

})();
