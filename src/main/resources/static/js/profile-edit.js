const profileText = window.profileMessages;

const profileContent =
    document.getElementById('profile-content');

const profileMessage =
    document.getElementById('profile-message');

const profileForm =
    document.getElementById('profile-form');

const profileFields =
    document.getElementById('profile-fields');

const profileActions =
    document.getElementById('profile-actions');


const saveButton =
    document.getElementById('profile-save-button');

const cancelButton =
    document.getElementById('profile-cancel-button');

const backButton =
    document.getElementById('profile-back-button');

const profileImage =
    document.getElementById('profile-image');

const profileAvatarPlaceholder =
    document.getElementById('profile-avatar-placeholder');

const profileImageInput =
    document.getElementById('profile-image-input');

const profileImageChangeButton =
    document.getElementById('profile-image-change-button');

const profileImageDeleteButton =
    document.getElementById('profile-image-delete-button');

const profileImageMessage =
    document.getElementById('profile-image-message');

let imageBusy = false;

const fields = {
    nickname: document.getElementById('profile-nickname'),
    tennisStartedAt: document.getElementById('profile-tennis-started-at'),
    dominantHand: document.getElementById('profile-dominant-hand'),
    forehandGrip: document.getElementById('profile-forehand-grip'),
    backhandType: document.getElementById('profile-backhand-type'),
    playStyle: document.getElementById('profile-play-style'),
    bio: document.getElementById('profile-bio')
};

const areaEditButton =
    document.getElementById('profile-area-edit');

const areaSummaryList =
    document.getElementById('profile-area-summary-list');

const profileDraftKey = 'replay.profile.edit.draft';

let navigatingToAreas = false;

let currentProfile = null;

let saving = false;

const preferenceButtons = [
    ...document.querySelectorAll(
        '.profile-preference-option'
    )
];

const preferenceLabels = new Map(
    preferenceButtons.map(button => [
        button,
        button.textContent.trim()
    ])
);

function normalizePreferences(value) {

    return {
        preferredPlayFormats:
            [...new Set(value?.preferredPlayFormats ?? [])],

        preferredTimeSlots:
            [...new Set(value?.preferredTimeSlots ?? [])],

        playPurposes:
            [...new Set(value?.playPurposes ?? [])]
    };
}

let playPreferences = normalizePreferences(null);

function renderPlayPreferences() {

    for (const button of preferenceButtons) {

        const key = button.dataset.preference;
        const value = button.dataset.value;

        const index = playPreferences[key].indexOf(value);
        const selected = index >= 0;

        const label = preferenceLabels.get(button);

        button.textContent = selected
            ? `${index + 1}. ${label}`
            : label;

        button.classList.toggle('selected', selected);

        button.setAttribute(
            'aria-pressed',
            String(selected)
        );
    }
}

for (const button of preferenceButtons) {

    button.addEventListener('click', () => {

        if (!currentProfile || saving || imageBusy) {
            return;
        }

        const key = button.dataset.preference;
        const value = button.dataset.value;

        const values = [...playPreferences[key]];

        const index = values.indexOf(value);

        if (index >= 0) {

            values.splice(index, 1);

        } else {

            values.push(value);
        }

        playPreferences[key] = values;

        renderPlayPreferences();

        updateProfileUI();
    });
}


function renderProfileImage(profile) {

    const imageUrl = profile.profileImageUrl;

    profileImageChangeButton.textContent = imageUrl
        ? profileText.imageChange
        : profileText.imageAdd;

    profileImageDeleteButton.hidden = !imageUrl;

    if (imageUrl) {

        profileImage.src = imageUrl;
        profileImage.hidden = false;
        profileAvatarPlaceholder.hidden = true;

    } else {

        profileImage.hidden = true;
        profileImage.removeAttribute('src');
        profileAvatarPlaceholder.hidden = false;

    }
}

profileImage.addEventListener('error', () => {

    profileImage.hidden = true;
    profileAvatarPlaceholder.hidden = false;

});

async function resizeProfileImage(file) {

    const maxSize = 512;
    const maxBytes = 512 * 1024;

    const objectUrl = URL.createObjectURL(file);

    try {

        const image = await new Promise((resolve, reject) => {

            const img = new Image();

            img.onload = () => resolve(img);

            img.onerror = () => reject(
                new Error(profileText.imageProcessError)
            );

            img.src = objectUrl;

        });

        const cropSize = Math.min(
            image.naturalWidth,
            image.naturalHeight
        );

        const targetSize = Math.min(
            maxSize,
            cropSize
        );

        const canvas = document.createElement('canvas');

        canvas.width = targetSize;
        canvas.height = targetSize;

        const context = canvas.getContext('2d');

        if (!context) {
            throw new Error(profileText.imageProcessError);
        }

        context.fillStyle = '#ffffff';

        context.fillRect(
            0,
            0,
            targetSize,
            targetSize
        );

        context.drawImage(
            image,
            (image.naturalWidth - cropSize) / 2,
            (image.naturalHeight - cropSize) / 2,
            cropSize,
            cropSize,
            0,
            0,
            targetSize,
            targetSize
        );

        for (const quality of [0.9, 0.75, 0.6]) {

            const blob = await new Promise(resolve => {

                canvas.toBlob(
                    resolve,
                    'image/jpeg',
                    quality
                );

            });

            if (blob && blob.size <= maxBytes) {
                return blob;
            }

        }

        throw new Error(profileText.imageSizeError);

    } finally {

        URL.revokeObjectURL(objectUrl);

    }
}

function renderProfile(profile) {

    document.getElementById(
        'profile-display-name'
    ).textContent = profile.nickname;

    document.getElementById(
        'profile-username'
    ).textContent = '@' + profile.username;

    for (const [key, field] of Object.entries(fields)) {

        field.value = profile[key] ?? '';
    }

    playPreferences = normalizePreferences(
        profile.playPreferences
    );

    renderPlayPreferences();

    renderProfileImage(profile);
}

function setImageMessage(message, error = false) {

    profileImageMessage.textContent = message;

    profileImageMessage.classList.toggle(
        'error',
        error
    );
}

profileImageChangeButton.addEventListener('click', () => {

    if (saving || imageBusy) {
        return;
    }

    profileImageInput.click();

});

profileImageInput.addEventListener('change', async () => {

    const file = profileImageInput.files[0];

    profileImageInput.value = '';

    if (!file || saving || imageBusy) {
        return;
    }

    imageBusy = true;

    updateProfileUI();

    setImageMessage(profileText.imageUploading);

    try {

        const blob = await resizeProfileImage(file);

        const formData = new FormData();

        formData.append(
            'file',
            blob,
            'profile.jpg'
        );

        currentProfile = await api(
            '/api/me/profile/image',
            {
                method: 'POST',
                body: formData
            }
        );

        renderProfileImage(currentProfile);

        setImageMessage(profileText.imageSaved);

    } catch (error) {

        setImageMessage(
            error.message || profileText.imageProcessError,
            true
        );

    } finally {

        imageBusy = false;

        updateProfileUI();

    }
});

profileImageDeleteButton.addEventListener('click', async () => {

    if (saving || imageBusy) {
        return;
    }

    if (!window.confirm(profileText.imageDeleteConfirm)) {
        return;
    }

    imageBusy = true;

    updateProfileUI();

    setImageMessage(profileText.imageDeleting);

    try {

        currentProfile = await api(
            '/api/me/profile/image',
            {
                method: 'DELETE'
            }
        );

        renderProfileImage(currentProfile);

        setImageMessage(profileText.imageDeleted);

    } catch (error) {

        setImageMessage(
            error.message || profileText.imageProcessError,
            true
        );

    } finally {

        imageBusy = false;

        updateProfileUI();

    }
});

function updateProfileUI() {

    const busy = saving || imageBusy;

    profileFields.disabled = busy;
    profileActions.hidden = false;

    saveButton.disabled = busy || !hasUnsavedChanges();
    cancelButton.disabled = busy;
    backButton.disabled = busy;

    profileImageChangeButton.disabled = busy;
    profileImageDeleteButton.disabled = busy;
}

async function loadActivityAreaSummary() {

    try {

        const areas = await api(
            '/api/me/profile/activity-areas'
        );

        areaSummaryList.replaceChildren();

        if (!areas.length) {

            areaSummaryList.textContent =
                profileText.areaEmpty;

            return;
        }

        for (const area of areas) {

            const row = document.createElement('div');

            row.className = 'profile-area-summary-item';

            const svg = document.createElementNS(
                'http://www.w3.org/2000/svg',
                'svg'
            );

            svg.setAttribute('viewBox', '0 0 24 24');
            svg.setAttribute('width', '16');
            svg.setAttribute('height', '16');
            svg.setAttribute('fill', 'none');
            svg.setAttribute('stroke', 'currentColor');
            svg.setAttribute('stroke-width', '1.7');
            svg.setAttribute('stroke-linecap', 'round');
            svg.setAttribute('stroke-linejoin', 'round');
            svg.setAttribute('aria-hidden', 'true');

            const path = document.createElementNS(
                'http://www.w3.org/2000/svg',
                'path'
            );

            path.setAttribute(
                'd',
                area.primary
                    ? 'm12 3 2.8 5.7 6.2.9-4.5 4.4 1.1 6.2-5.6-3-5.6 3 1.1-6.2L3 9.6l6.2-.9Z'
                    : 'M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1 1 16 0ZM12 7a3 3 0 1 0 0 6 3 3 0 0 0 0-6Z'
            );

            svg.append(path);

            const label = document.createElement('span');

            label.textContent =
                profileText.language === 'en'
                    ? area.fullNameEn
                    : area.fullName;

            if (area.primary) {

                row.classList.add('primary');

                svg.setAttribute('role', 'img');
                svg.removeAttribute('aria-hidden');

                svg.setAttribute(
                    'aria-label',
                    profileText.areaPrimary
                );
            }

            row.append(svg, label);

            areaSummaryList.append(row);
        }

    } catch (error) {

        areaSummaryList.textContent = error.message;
    }
}

function saveProfileDraft() {

    const values = {};

    for (const [key, field] of Object.entries(fields)) {

        values[key] = field.value;
    }

    sessionStorage.setItem(
        profileDraftKey,
        JSON.stringify({
            username: currentProfile.username,
            values,
            playPreferences: normalizePreferences(
                playPreferences
            )
        })
    );
}

function restoreProfileDraft() {

    const url = new URL(window.location.href);

    const navigation = performance
        .getEntriesByType('navigation')[0];

    const shouldRestore =
        url.searchParams.get('restoreDraft') === 'true'
        || navigation?.type === 'back_forward';

    try {

        const raw = sessionStorage.getItem(profileDraftKey);

        sessionStorage.removeItem(profileDraftKey);

        if (!shouldRestore || !raw) return;

        const draft = JSON.parse(raw);

        if (draft.username !== currentProfile.username) {
            return;
        }

        for (const [key, field] of Object.entries(fields)) {

            if (typeof draft.values?.[key] === 'string') {

                field.value = draft.values[key];
            }
        }

        if (draft.playPreferences) {

            playPreferences = normalizePreferences(
                draft.playPreferences
            );

            renderPlayPreferences();
        }

    } catch (error) {

        console.warn('Profile draft restore failed.', error);

    } finally {

        if (shouldRestore) {

            url.searchParams.delete('restoreDraft');

            history.replaceState(
                history.state,
                '',
                url.pathname + url.search + url.hash
            );
        }
    }
}

areaEditButton.onclick = () => {

    if (!currentProfile || saving || imageBusy) return;

    try {

        saveProfileDraft();

    } catch (error) {

        profileMessage.textContent = error.message;
        return;
    }

    navigatingToAreas = true;

    window.location.assign('/profile/activity-areas');
};

async function loadProfile() {

    try {

        currentProfile = await api('/api/me/profile');

        renderProfile(currentProfile);

        restoreProfileDraft();

        loadActivityAreaSummary();

        profileContent.hidden = false;
        profileMessage.textContent = '';

        updateProfileUI();

    } catch (error) {

        profileMessage.textContent = error.message;
    }
}

function hasUnsavedChanges() {

    if (!currentProfile) return false;

    const fieldsChanged = Object.entries(fields).some(
        ([key, field]) => {
            const value = field.value.trim();
            const original = String(
                currentProfile[key] ?? ''
            ).trim();

            return value !== original;
        }
    );

    const preferencesChanged =
        JSON.stringify(
            normalizePreferences(playPreferences)
        )
        !== JSON.stringify(
            normalizePreferences(
                currentProfile.playPreferences
            )
        );

    return fieldsChanged || preferencesChanged;
}

for (const field of Object.values(fields)) {

    field.addEventListener('input', updateProfileUI);
    field.addEventListener('change', updateProfileUI);
}

function leaveProfileEdit() {

    if (saving || imageBusy) return;

    window.location.assign('/profile');
}

cancelButton.onclick = leaveProfileEdit;
backButton.onclick = leaveProfileEdit;

profileForm.onsubmit = async event => {

    event.preventDefault();

    if (!currentProfile
        || saving
        || imageBusy
        || !hasUnsavedChanges()) return;

    const request = {};

    for (const [key, field] of Object.entries(fields)) {

        request[key] = field.value.trim() || null;
    }

    request.playPreferences = normalizePreferences(
        playPreferences
    );

    if (!request.nickname) {

        fields.nickname.value = '';
        fields.nickname.reportValidity();

        return;
    }

    saving = true;

    updateProfileUI();

    profileMessage.textContent = profileText.saving;

    try {

        currentProfile = await api('/api/me/profile', {
            method: 'PUT',
            body: JSON.stringify(request)
        });

        renderProfile(currentProfile);

        saving = false;

        window.location.replace('/profile');

    } catch (error) {

        profileMessage.textContent = error.message;

    } finally {

        saving = false;

        updateProfileUI();
    }
};

window.addEventListener('beforeunload', event => {

    if (navigatingToAreas) return;

    if (!hasUnsavedChanges() && !saving && !imageBusy) return;

    event.preventDefault();
    event.returnValue = '';
});

window.addEventListener('pageshow', event => {

    navigatingToAreas = false;

    if (event.persisted && currentProfile) {

        restoreProfileDraft();

        loadActivityAreaSummary();

        updateProfileUI();
    }
});

loadProfile();