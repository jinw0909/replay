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

    const playTimeOrder = [
        'WEEKDAY_MORNING',
        'WEEKDAY_AFTERNOON',
        'WEEKDAY_EVENING',
        'WEEKEND_MORNING',
        'WEEKEND_AFTERNOON',
        'WEEKEND_EVENING'
    ];

    const playPurposeOrder = [
        'SKILL_IMPROVEMENT',
        'RALLY_PRACTICE',
        'FRIENDLY_MATCH',
        'TOURNAMENT_PREPARATION',
        'SOCIALIZING',
        'FITNESS'
    ];

    function renderPreferenceTags(id, labels) {

        const list = byId(id);
        const row = list.parentElement;

        list.replaceChildren();

        for (const label of labels.filter(Boolean)) {

            const tag = document.createElement('span');

            tag.className = 'portfolio-preference-tag';
            tag.textContent = label;

            list.append(tag);
        }

        row.hidden = list.childElementCount === 0;

        return !row.hidden;
    }

    function renderPlayPreferences(preferences) {

        const container = byId(
            'portfolio-play-preferences'
        );

        const format = preferences?.preferredPlayFormat;

        const selectedTimes = new Set(
            preferences?.preferredTimeSlots ?? []
        );

        const selectedPurposes = new Set(
            preferences?.playPurposes ?? []
        );

        const timeLabels = playTimeOrder
            .filter(value => selectedTimes.has(value))
            .map(value => {

                const [day, time] = value.split('_');

                return [
                    text.playDays[day],
                    text.playTimes[time]
                ].join(' ');
            });

        const purposeLabels = playPurposeOrder
            .filter(value => selectedPurposes.has(value))
            .map(value => text.playPurposes[value]);

        const hasFormat = renderPreferenceTags(
            'portfolio-preferred-format',
            format ? [text.playFormats[format]] : []
        );

        const hasTimes = renderPreferenceTags(
            'portfolio-preferred-times',
            timeLabels
        );

        const hasPurposes = renderPreferenceTags(
            'portfolio-play-purposes',
            purposeLabels
        );

        container.hidden = !(
            hasFormat || hasTimes || hasPurposes
        );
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

        renderPlayPreferences(profile.playPreferences);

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

    async function loadActivityAreas() {

        const container = byId('portfolio-activity-areas');
        const list = byId('portfolio-area-list');

        container.hidden = true;
        list.replaceChildren();

        try {

            const areas = await api(
                `${profileUrl}/activity-areas`
            );

            if (!areas.length) return;

            for (const area of areas) {

                const item = document.createElement('span');

                item.className = 'portfolio-area-tag';

                if (area.primary) {

                    item.classList.add('primary');

                    const star = document.createElementNS(
                        'http://www.w3.org/2000/svg',
                        'svg'
                    );

                    star.setAttribute('viewBox', '0 0 24 24');
                    star.setAttribute('fill', 'currentColor');
                    star.setAttribute('role', 'img');
                    star.setAttribute('aria-label', text.areaPrimary);

                    const path = document.createElementNS(
                        'http://www.w3.org/2000/svg',
                        'path'
                    );

                    path.setAttribute(
                        'd',
                        'm12 3 2.8 5.7 6.2.9-4.5 4.4 1.1 6.2-5.6-3-5.6 3 1.1-6.2L3 9.6l6.2-.9Z'
                    );

                    star.append(path);
                    item.append(star);
                }

                const label = document.createElement('span');

                label.textContent = text.language === 'en'
                    ? area.fullNameEn
                    : area.fullName;

                item.append(label);

                list.append(item);
            }

            container.hidden = false;

        } catch (error) {

            console.warn(
                'Failed to load activity areas.',
                error
            );
        }
    }

    async function initialize() {

        message.textContent = text.loading;

        try {

            const profile = await api(profileUrl);

            renderProfile(profile);

            content.hidden = false;

            message.textContent = '';

            await Promise.all([
                loadActivityAreas(),
                window.ProfileVideoPlayer.initialize({
                    ownProfile,
                    username: profile.username
                })
            ]);

        } catch (error) {

            message.textContent = error.message;
        }
    }

    initialize();

})();
