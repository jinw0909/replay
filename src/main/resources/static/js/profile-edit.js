const editSection = document.querySelector(
    '.profile-edit-page'
).dataset.section;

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

const fields = Object.fromEntries(Object.entries({
    nickname: document.getElementById('profile-nickname'),
    tennisStartedAt: document.getElementById('profile-tennis-started-at'),
    dominantHand: document.getElementById('profile-dominant-hand'),
    forehandGrip: document.getElementById('profile-forehand-grip'),
    backhandType: document.getElementById('profile-backhand-type'),
    playStyle: document.getElementById('profile-play-style'),
    bio: document.getElementById('profile-bio')
}).filter(([, field]) => field != null));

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

    if (!profileImage) return;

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

profileImage?.addEventListener('error', () => {

    profileImage.hidden = true;
    profileAvatarPlaceholder.hidden = false;

});

function renderProfile(profile) {

    if (editSection === 'basic') {
        document.getElementById(
            'profile-display-name'
        ).textContent = profile.nickname;

        document.getElementById(
            'profile-username'
        ).textContent = '@' + profile.username;
    }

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

profileImageChangeButton?.addEventListener('click', () => {

    if (saving || imageBusy) {
        return;
    }

    profileImageInput.click();

});

profileImageInput?.addEventListener('change', async () => {

    const file = profileImageInput.files[0];

    profileImageInput.value = '';

    if (!file || saving || imageBusy) {
        return;
    }

    imageBusy = true;

    updateProfileUI();

    setImageMessage(profileText.imageUploading);

    try {

        const blob = await window.ProfileImageEditor.resize(file, profileText);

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

profileImageDeleteButton?.addEventListener('click', async () => {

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

    if (profileImageChangeButton) {
        profileImageChangeButton.disabled = busy;
        profileImageDeleteButton.disabled = busy;
    }
}

async function loadProfile() {

    try {

        currentProfile = await api('/api/me/profile');

        renderProfile(currentProfile);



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

    return fieldsChanged
        || (editSection === 'matching' && preferencesChanged);
}

for (const field of Object.values(fields)) {

    field.addEventListener('input', updateProfileUI);
    field.addEventListener('change', updateProfileUI);
}

function profileReturnUrl() {

    const sections = {
        matching: 'portfolio-matching-section',
        'tennis-details': 'portfolio-tennis-section',
        bio: 'portfolio-bio-section'
    };

    const target = sections[editSection];

    return target
        ? `/profile#${target}`
        : '/profile';
}

function leaveProfileEdit() {

    if (saving || imageBusy) return;

    window.location.assign(profileReturnUrl());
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

    if (editSection === 'matching') {
        request.playPreferences = normalizePreferences(
            playPreferences
        );
    }

    if (editSection === 'basic' && !request.nickname) {

        fields.nickname.value = '';
        fields.nickname.reportValidity();

        return;
    }

    saving = true;

    updateProfileUI();

    profileMessage.textContent = profileText.saving;

    try {

        currentProfile = await api(`/api/me/profile/${editSection}`, {
            method: 'PUT',
            body: JSON.stringify(request)
        });

        renderProfile(currentProfile);

        saving = false;

        window.location.replace(profileReturnUrl());

    } catch (error) {

        profileMessage.textContent = error.message;

    } finally {

        saving = false;

        updateProfileUI();
    }
};

window.addEventListener('beforeunload', event => {


    if (!hasUnsavedChanges() && !saving && !imageBusy) return;

    event.preventDefault();
    event.returnValue = '';
});

loadProfile();