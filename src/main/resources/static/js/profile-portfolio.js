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
        : '/api/players/profile/'
            + encodeURIComponent(username);

    const visibilityButton = byId(
        'portfolio-tennis-visibility'
    );

    function renderVisibility(value) {
        if (!visibilityButton) return;

        visibilityButton.setAttribute(
            'aria-checked', String(value === true)
        );

        byId('portfolio-visibility-label').textContent = value
            ? text.visibilityPublic
            : text.visibilityPrivate;

        byId('portfolio-visibility-slash').toggleAttribute(
            'hidden', value === true
        );

        visibilityButton.disabled = false;
    }

    if (visibilityButton) {
        visibilityButton.onclick = async () => {
            const value =
                visibilityButton.getAttribute('aria-checked') !== 'true';

            const status = byId('portfolio-visibility-message');

            visibilityButton.disabled = true;
            status.hidden = true;

            try {
                const result = await api(
                    '/api/me/profile/tennis-details/visibility',
                    {
                        method: 'PUT',
                        body: JSON.stringify({
                            tennisDetailsPublic: value
                        })
                    }
                );

                renderVisibility(result.tennisDetailsPublic);

            } catch (error) {
                status.textContent = error.message;
                status.hidden = false;

            } finally {
                visibilityButton.disabled = false;
            }
        };
    }

    const bioEdit = byId('portfolio-bio-edit');
    const bioForm = byId('portfolio-bio-form');
    const bioInput = byId('portfolio-bio-input');
    const bioSave = byId('portfolio-bio-save');
    const bioCancel = byId('portfolio-bio-cancel');
    const bioMessage = byId('portfolio-bio-message');

    let currentBio = '';
    let bioSaving = false;

    function renderBio(value) {
        currentBio = value || '';

        const bio = byId('portfolio-bio');

        bio.textContent = currentBio || (ownProfile ? text.unset : '');
        bio.classList.toggle('public-profile-unset', !currentBio);

        byId('portfolio-bio-section').hidden =
            !ownProfile && !currentBio.trim();
    }

    function closeBioEditor() {
        bioForm.hidden = true;
        bioEdit.hidden = false;
        byId('portfolio-bio').hidden = false;
        bioInput.value = currentBio;
        bioMessage.hidden = true;
    }

    function updateBioEditor() {
        bioSave.disabled =
            bioSaving || bioInput.value.trim() === currentBio.trim();

        bioCancel.disabled = bioSaving;
        bioInput.disabled = bioSaving;
    }

    if (bioEdit) {

        bioEdit.onclick = () => {
            bioInput.value = currentBio;
            bioMessage.hidden = true;

            byId('portfolio-bio').hidden = true;
            bioEdit.hidden = true;
            bioForm.hidden = false;

            updateBioEditor();
            bioInput.focus({ preventScroll: true });
        };

        bioInput.addEventListener('input', updateBioEditor);

        bioCancel.onclick = () => {
            if (!bioSaving) closeBioEditor();
        };

        bioForm.onsubmit = async event => {
            event.preventDefault();

            if (bioSaving || bioSave.disabled) return;

            bioSaving = true;
            bioMessage.hidden = true;
            updateBioEditor();

            try {
                const result = await api('/api/me/profile/bio', {
                    method: 'PUT',
                    body: JSON.stringify({
                        bio: bioInput.value.trim() || null
                    })
                });

                renderBio(result.bio);
                closeBioEditor();

            } catch (error) {
                bioMessage.textContent = error.message;
                bioMessage.hidden = false;

            } finally {
                bioSaving = false;
                updateBioEditor();
            }
        };

        window.addEventListener('beforeunload', event => {
            if (bioSaving || (
                !bioForm.hidden
                && bioInput.value.trim() !== currentBio.trim()
            )) {
                event.preventDefault();
                event.returnValue = '';
            }
        });
    }

    function updateMatchingVisibility() {
        byId('portfolio-matching-section').hidden =
            !ownProfile
            && byId('portfolio-activity-areas').hidden
            && byId('portfolio-play-preferences').hidden;
    }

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

        if (ownProfile && list.childElementCount === 0) {
            const unset = document.createElement('span');
            unset.className = 'public-profile-unset';
            unset.textContent = text.unset;
            list.append(unset);
        }

        row.hidden = list.childElementCount === 0;

        return !row.hidden;
    }

    function renderPlayPreferences(preferences) {

        const container = byId(
            'portfolio-play-preferences'
        );

        const formats = preferences?.preferredPlayFormats ?? [];

        const selectedTimes =
            preferences?.preferredTimeSlots ?? [];

        const selectedPurposes =
            preferences?.playPurposes ?? [];

        const timeLabels = selectedTimes
            .map(value => {

                const [day, time] = value.split('_');

                return [
                    text.playDays[day],
                    text.playTimes[time]
                ].join(' ');
            });

        const formatLabels = formats
            .map(value => text.playFormats[value])
            .filter(Boolean);

        const purposeLabels = selectedPurposes
            .map(value => text.playPurposes[value])
            .filter(Boolean);

        const hasFormat = renderPreferenceTags(
            'portfolio-preferred-format',
            formatLabels
        );

        const hasTimes = renderPreferenceTags(
            'portfolio-preferred-times',
            timeLabels
        );

        const hasPurposes = renderPreferenceTags(
            'portfolio-play-purposes',
            purposeLabels
        );

        container.hidden = !ownProfile && !(
            hasFormat || hasTimes || hasPurposes
        );

        byId('portfolio-play-heading').hidden =
            container.hidden;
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

        renderBio(profile.bio);

        renderImage(profile.profileImageUrl);

        if (ownProfile) {
            window.ProfileBasicEditor.initialize(
                profile,
                renderImage
            );
        }

        renderExperience(profile.tennisStartedAt);

        renderPlayPreferences(profile.playPreferences);
        updateMatchingVisibility();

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

        const detailFields = [
            ['portfolio-tennis-started-at', profile.tennisStartedAt],
            ['portfolio-dominant-hand', profile.dominantHand],
            ['portfolio-forehand-grip', profile.forehandGrip],
            ['portfolio-backhand-type', profile.backhandType],
            ['portfolio-play-style', profile.playStyle]
        ];

        const hasDetails = detailFields.some(
            ([, value]) => value != null && String(value).trim() !== ''
        );

        byId('portfolio-tennis-section').hidden =
            !ownProfile && (!profile.tennisDetailsPublic || !hasDetails);

        for (const [id, value] of detailFields) {
            byId(id).parentElement.hidden =
                !ownProfile && !value;
        }

        renderVisibility(profile.tennisDetailsPublic);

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

            if (!areas.length) {
                if (ownProfile) {
                    list.textContent = text.unset;
                    container.hidden = false;
                }

                return;
            }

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

            if (ownProfile) {
                list.textContent = error.message;
                container.hidden = false;
            }

        } finally {
            updateMatchingVisibility();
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

            if (ownProfile && window.location.hash) {

                const target = byId(
                    window.location.hash.slice(1)
                );

                if (target) {
                    requestAnimationFrame(() => {
                        target.scrollIntoView({
                            block: 'start',
                            behavior: 'instant'
                        });
                    });
                }
            }

        } catch (error) {

            message.textContent = error.message;
        }
    }

    initialize();

})();
