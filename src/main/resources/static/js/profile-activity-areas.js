function renderReorderIcon(button, path) {
    const ns = 'http://www.w3.org/2000/svg';

    const svg = document.createElementNS(ns, 'svg');

    svg.setAttribute('viewBox', '0 0 24 24');
    svg.setAttribute('width', '20');
    svg.setAttribute('height', '20');
    svg.setAttribute('fill', 'none');
    svg.setAttribute('stroke', 'currentColor');
    svg.setAttribute('stroke-width', '1.7');
    svg.setAttribute('stroke-linecap', 'round');
    svg.setAttribute('stroke-linejoin', 'round');
    svg.setAttribute('aria-hidden', 'true');

    const icon = document.createElementNS(ns, 'path');
    icon.setAttribute('d', path);

    svg.append(icon);
    button.replaceChildren(svg);
}

(() => {

    const text = window.areaMessages;
    const english = text.language === 'en';

    const url = '/api/me/profile/activity-areas';

    const byId = id => document.getElementById(id);

    const content = byId('area-content');
    const message = byId('area-message');
    const selectedList = byId('area-selected');
    const optionsList = byId('area-options');
    const pathList = byId('area-path');
    const search = byId('area-search');
    const count = byId('area-count');
    const save = byId('area-save');

    const regions = new Map();
    const children = new Map();
    const paths = new Map();

    let selected = [];
    let original = '[]';

    let currentParent = null;
    let saving = false;
    let initialized = false;

    const nameOf = region =>
        english ? region.nameEn : region.name;

    function createElement(tag, className, value) {

        const element = document.createElement(tag);

        if (className) element.className = className;

        if (value !== undefined) {
            element.textContent = value;
        }

        return element;
    }

    function button(label, action, className = 'area-icon-button') {

        const element = createElement(
            'button', className, label
        );

        element.type = 'button';
        element.disabled = saving;

        element.onclick = () => {

            if (!saving) action();
        };

        return element;
    }

    function buildIndex(items) {

        for (const region of items) {

            regions.set(region.id, region);

            const parent = region.parentId ?? null;

            if (!children.has(parent)) {
                children.set(parent, []);
            }

            children.get(parent).push(region);
        }

        for (const region of items) {

            const hierarchy = [];
            const visited = new Set();

            let current = region;

            while (current && !visited.has(current.id)) {

                visited.add(current.id);
                hierarchy.unshift(current);

                current = regions.get(current.parentId);
            }

            paths.set(region.id, hierarchy);
        }
    }

    function fullName(regionId, useEnglish = english) {

        return (paths.get(regionId) || [])
            .map(region =>
                useEnglish ? region.nameEn : region.name
            )
            .join(' ');
    }

    function findSelected(id) {

        return selected.find(a => a.regionId === id);
    }

    function hasChanges() {

        return JSON.stringify(selected) !== original;
    }

    function toggleRegion(id) {

        const region = regions.get(id);

        if (saving || !region?.selectable) return;

        if (findSelected(id)) {

            selected = selected.filter(
                a => a.regionId !== id
            );

        } else {

            if (selected.length >= 5) {

                message.textContent = text.limit;
                return;
            }

            selected.push({
                regionId: id,
                primary: false
            });
        }

        message.textContent = '';
        render();
    }

    function togglePrimary(id) {

        const item = findSelected(id);

        if (!item) return;

        const value = !item.primary;

        for (const area of selected) {

            area.primary =
                area.regionId === id && value;
        }

        render();
    }

    function move(index, offset) {

        const target = index + offset;

        if (target < 0 || target >= selected.length) {
            return;
        }

        [selected[index], selected[target]] =
            [selected[target], selected[index]];

        render();
    }

    function renderSelected() {

        selectedList.replaceChildren();

        count.textContent = `${selected.length} / 5`;

        if (!selected.length) {

            selectedList.append(
                createElement(
                    'p', 'profile-message', text.empty
                )
            );

            return;
        }

        selected.forEach((area, index) => {

            const row = createElement('div', 'area-row');

            const star = button(
                area.primary ? '★' : '☆',
                () => togglePrimary(area.regionId)
            );

            star.classList.toggle(
                'area-primary-active',
                area.primary
            );

            star.setAttribute('aria-label', text.primary);
            star.setAttribute(
                'aria-pressed',
                String(area.primary)
            );

            const label = createElement(
                'div', 'area-row-label'
            );

            label.append(
                createElement(
                    'span', '',
                    fullName(area.regionId)
                )
            );

            if (area.primary) {

                label.append(
                    createElement(
                        'small',
                        'area-primary-label',
                        text.primary
                    )
                );
            }

            const up = button('↑', () => move(index, -1));
            const down = button('↓', () => move(index, 1));

            up.disabled = saving || index === 0;

            down.disabled =
                saving || index === selected.length - 1;

            renderReorderIcon(up, 'm6 15 6-6 6 6');
            up.setAttribute('aria-label', text.up);
            renderReorderIcon(down, 'm6 9 6 6 6-6');
            down.setAttribute('aria-label', text.down);

            const remove = button(
                '×',
                () => toggleRegion(area.regionId)
            );

            renderReorderIcon(remove, 'M18 6 6 18M6 6l12 12');
            remove.setAttribute('aria-label', text.remove);

            row.append(star, label, up, down, remove);

            selectedList.append(row);
        });
    }

    function navigate(parentId) {

        currentParent = parentId;
        search.value = '';

        render();
    }

    function renderPath() {

        pathList.replaceChildren();

        if (search.value.trim()) return;

        pathList.append(
            button(
                text.country,
                () => navigate(null),
                'area-path-button'
            )
        );

        for (const region of paths.get(currentParent) || []) {

            pathList.append(
                createElement('span', '', '›'),
                button(
                    nameOf(region),
                    () => navigate(region.id),
                    'area-path-button'
                )
            );
        }
    }

    function createOption(region, label, allowNavigation) {

        const row = createElement('div', 'area-row');

        const check = createElement(
            'label', 'area-option-label'
        );

        const input = document.createElement('input');

        input.type = 'checkbox';
        input.checked = !!findSelected(region.id);

        input.disabled =
            saving
            || !region.selectable
            || (!input.checked && selected.length >= 5);

        input.onchange = () => toggleRegion(region.id);

        check.append(
            input,
            createElement('span', '', label)
        );

        row.append(check);

        if (allowNavigation && children.has(region.id)) {

            row.append(
                button(
                    '›',
                    () => navigate(region.id)
                )
            );
        }

        return row;
    }

    function normalize(value) {

        return value.toLowerCase().replace(/\s+/g, '');
    }

    function renderOptions() {

        optionsList.replaceChildren();

        const query = normalize(search.value.trim());

        if (query) {

            const matches = [...regions.values()]
                .filter(region => {

                    if (!region.selectable) return false;

                    return [
                        fullName(region.id, false),
                        fullName(region.id, true)
                    ].some(value =>
                        normalize(value).includes(query)
                    );
                });

            for (const region of matches) {

                optionsList.append(
                    createOption(
                        region,
                        fullName(region.id),
                        false
                    )
                );
            }

            if (!matches.length) {

                optionsList.append(
                    createElement(
                        'p',
                        'profile-message',
                        text.noResults
                    )
                );
            }

            return;
        }

        const parent = regions.get(currentParent);

        if (parent?.selectable) {

            optionsList.append(
                createOption(
                    parent,
                    `${nameOf(parent)} ${text.all}`,
                    false
                )
            );
        }

        for (const region of children.get(currentParent) || []) {

            optionsList.append(
                createOption(
                    region,
                    nameOf(region),
                    true
                )
            );
        }
    }

    function render() {

        renderSelected();
        renderPath();
        renderOptions();

        search.disabled = saving;

        save.disabled =
            saving || !initialized || !hasChanges();
    }

    search.oninput = render;

    save.onclick = async () => {

        if (saving || !initialized || !hasChanges()) {
            return;
        }

        saving = true;

        message.textContent = text.saving;

        render();

        try {

            await api(url, {
                method: 'PUT',
                body: JSON.stringify({
                    areas: selected
                })
            });

            original = JSON.stringify(selected);
            saving = false;

            window.location.replace(
                '/profile#portfolio-matching-section'
            );

        } catch (error) {

            message.textContent = error.message;

        } finally {

            saving = false;
            render();
        }
    };

    window.addEventListener('beforeunload', event => {

        if (!saving && !hasChanges()) return;

        event.preventDefault();
        event.returnValue = '';
    });

    async function initialize() {

        try {

            const [items, areas] = await Promise.all([
                api('/api/regions?countryCode=KR'),
                api(url)
            ]);

            buildIndex(items);

            selected = areas.map(area => ({
                regionId: area.regionId,
                primary: area.primary
            }));

            original = JSON.stringify(selected);

            initialized = true;
            content.hidden = false;
            message.textContent = '';

            render();

        } catch (error) {

            message.textContent = error.message;
        }
    }

    initialize();

})();
