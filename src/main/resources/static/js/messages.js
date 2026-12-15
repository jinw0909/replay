const searchText = window.userSearchMessages;

const searchForm =
    document.getElementById('user-search-form');

const searchInput =
    document.getElementById('user-search-input');

const searchButton =
    document.getElementById('user-search-button');

const searchMessage =
    document.getElementById('user-search-message');

const searchResults =
    document.getElementById('user-search-results');

const conversationEmpty =
    document.getElementById('conversation-empty');

let searching = false;

function createUserItem(user) {

    const link = document.createElement('a');

    link.className = 'user-search-item';
    link.href = '/users/' + encodeURIComponent(user.username);

    const avatar = document.createElement('div');
    avatar.className = 'user-search-avatar';

    const placeholder = document.createElement('span');

    placeholder.textContent = Array.from(
        user.nickname || user.username
    )[0].toUpperCase();

    avatar.append(placeholder);

    if (user.profileImageUrl) {

        const image = document.createElement('img');

        image.alt = '';

        image.onload = () => {
            placeholder.hidden = true;
        };

        image.onerror = () => {
            image.remove();
            placeholder.hidden = false;
        };

        avatar.append(image);

        image.src = user.profileImageUrl;
    }

    const identity = document.createElement('div');
    identity.className = 'user-search-identity';

    const nickname = document.createElement('strong');

    nickname.textContent = user.nickname;

    const username = document.createElement('span');

    username.textContent = '@' + user.username;

    identity.append(nickname, username);

    const chevron = document.createElement('span');

    chevron.className = 'user-search-chevron';
    chevron.textContent = '›';
    chevron.setAttribute('aria-hidden', 'true');

    link.append(avatar, identity, chevron);

    return link;
}

function renderSearchResults(users) {

    searchResults.replaceChildren();

    searchResults.hidden = users.length === 0;

    for (const user of users) {

        searchResults.append(
            createUserItem(user)
        );
    }

    searchMessage.textContent = users.length === 0
        ? searchText.empty
        : '';
}

searchForm.onsubmit = async event => {

    event.preventDefault();

    if (searching) return;

    const keyword = searchInput.value.trim();

    if (keyword.length < 2) return;

    searching = true;

    searchButton.disabled = true;
    searchInput.disabled = true;

    searchResults.hidden = true;
    conversationEmpty.hidden = true;

    searchMessage.textContent = searchText.loading;

    try {

        const users = await api(
            '/api/users/search?username='
            + encodeURIComponent(keyword)
        );

        renderSearchResults(users);

    } catch (error) {

        searchMessage.textContent = error.message;

    } finally {

        searching = false;

        searchInput.disabled = false;
        searchButton.disabled = false;
    }
};

searchInput.addEventListener('input', () => {

    if (searchInput.value.trim()) return;

    searchResults.replaceChildren();
    searchResults.hidden = true;

    searchMessage.textContent = '';

    conversationEmpty.hidden = false;
});
