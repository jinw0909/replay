const publicProfileText = window.publicProfileMessages;

const publicProfilePage =
    document.querySelector('.public-profile-page');

const publicProfileContent =
    document.getElementById('public-profile-content');

const publicProfileMessage =
    document.getElementById('public-profile-message');

const publicProfileImage =
    document.getElementById('public-profile-image');

const publicProfileAvatarPlaceholder =
    document.getElementById('public-profile-avatar-placeholder');

const profileUsername = publicProfilePage.dataset.username;

function setProfileValue(id, value) {

    const element = document.getElementById(id);

    const empty =
        value == null || String(value).trim() === '';

    element.textContent = empty
        ? publicProfileText.unset
        : value;

    element.classList.toggle(
        'public-profile-unset',
        empty
    );
}

function renderPublicProfileImage(imageUrl) {

    publicProfileImage.hidden = true;
    publicProfileAvatarPlaceholder.hidden = false;

    if (!imageUrl) {

        publicProfileImage.removeAttribute('src');

        return;
    }

    publicProfileImage.onload = () => {

        publicProfileImage.hidden = false;

        publicProfileAvatarPlaceholder.hidden = true;
    };

    publicProfileImage.onerror = () => {

        publicProfileImage.hidden = true;

        publicProfileAvatarPlaceholder.hidden = false;
    };

    publicProfileImage.src = imageUrl;
}

function renderPublicProfile(profile) {

    setProfileValue(
        'public-profile-nickname',
        profile.nickname
    );

    setProfileValue(
        'public-profile-username',
        '@' + profile.username
    );

    setProfileValue(
        'public-profile-tennis-started-at',
        profile.tennisStartedAt
    );

    setProfileValue(
        'public-profile-dominant-hand',
        publicProfileText.hands[profile.dominantHand]
    );

    setProfileValue(
        'public-profile-forehand-grip',
        publicProfileText.grips[profile.forehandGrip]
    );

    setProfileValue(
        'public-profile-backhand-type',
        publicProfileText.backhands[profile.backhandType]
    );

    setProfileValue(
        'public-profile-play-style',
        profile.playStyle
    );

    setProfileValue(
        'public-profile-bio',
        profile.bio
    );

    renderPublicProfileImage(
        profile.profileImageUrl
    );
}

async function loadPublicProfile() {

    try {

        const profile = await api(
            '/api/users/profile/'
            + encodeURIComponent(profileUsername)
        );

        renderPublicProfile(profile);

        publicProfileContent.hidden = false;

        publicProfileMessage.textContent = '';

        window.loadPublicProfileVideos();

    } catch (error) {

        publicProfileContent.hidden = true;

        publicProfileMessage.textContent = error.message;
    }
}

loadPublicProfile();
