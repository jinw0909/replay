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

let currentProfile = null;

let saving = false;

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

    saveButton.disabled = busy;
    cancelButton.disabled = busy;

    profileImageChangeButton.disabled = busy;
    profileImageDeleteButton.disabled = busy;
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

    return Object.entries(fields).some(
        ([key, field]) => {
            const value = field.value.trim();
            const original = String(
                currentProfile[key] ?? ''
            ).trim();

            return value !== original;
        }
    );
}

cancelButton.onclick = () => {

    if (saving || imageBusy) return;

    window.location.assign('/profile');
};

profileForm.onsubmit = async event => {

    event.preventDefault();

    if (!currentProfile || saving || imageBusy) return;

    const request = {};

    for (const [key, field] of Object.entries(fields)) {

        request[key] = field.value.trim() || null;
    }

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

    if (!hasUnsavedChanges() && !saving && !imageBusy) return;

    event.preventDefault();
    event.returnValue = '';
});

loadProfile();