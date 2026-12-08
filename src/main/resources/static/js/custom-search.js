/**
 * RPGM Workbench
 * Builds the advanced search filter rows and maintains their submitted parameter names.
 */

// -------------------- Search Filter Builder -------------------- //
// @author Daniel Louis

document.querySelectorAll('.rpgm-filter-builder').forEach(builder => {
    const rows = builder.querySelector('.rpgm-filter-rows');
    const add = builder.querySelector('.rpgm-add-filter');
    const category = builder.closest('form').querySelector('[name="category"]');
    const fields = {
        GAME_SYSTEM: ['name', 'genre', 'ruleset', 'description', 'overview', 'terminology', 'group', 'option', 'owner'],
        CAMPAIGN: ['name', 'system', 'genre', 'ruleset', 'description', 'section', 'owner'],
        CHARACTER: ['name', 'system', 'genre', 'ruleset', 'description', 'gender', 'type', 'special_characteristics', 'option', 'owner'],
        USER: ['name', 'user']
    };
    const labels = {system: 'Game System', type: 'Character Type', owner: 'Created By', group: 'Option Group', option: 'Option Value', special_characteristics: 'Special Characteristics'};
    const options = new Map();
    const saved = new Map();
    builder.querySelectorAll('[data-field]').forEach(item => {
        const field = item.dataset.field;
        if (!options.has(field)) options.set(field, []);
        options.get(field).push(item.dataset.value);
    });
    builder.querySelectorAll('[data-parameter]').forEach(item => saved.set(item.dataset.parameter, item.dataset.value));
    const availableFields = () => fields[category?.value || builder.dataset.category] || [...new Set(Object.values(fields).flat())];
    const update = () => {
        [...rows.children].forEach((row, index) => {
            row.querySelector('select').name = `row_field_${index}`;
            row.querySelector('input[type="text"]').name = `row_value_${index}`;
            row.querySelector('input[type="checkbox"]').name = `row_not_${index}`;
        });
        add.disabled = rows.children.length >= 12;
    };
    const addRow = (field, value = '', excluded = false) => {
        if (rows.children.length >= 12) return;
        const row = document.createElement('div');
        row.className = 'd-flex flex-wrap align-items-center gap-2';
        const select = document.createElement('select');
        select.className = 'form-select rpgm-search-input w-auto';
        select.setAttribute('aria-label', 'Filter by');
        availableFields().forEach(key => {
            const option = document.createElement('option');
            option.value = key;
            option.textContent = labels[key] || key.charAt(0).toUpperCase() + key.slice(1);
            select.append(option);
        });
        if (field && availableFields().includes(field)) select.value = field;
        const input = document.createElement('input');
        input.type = 'text';
        input.className = 'form-control rpgm-search-input flex-grow-1 w-auto';
        input.maxLength = 256;
        input.value = value;
        input.setAttribute('aria-label', 'Filter value');
        const list = document.createElement('datalist');
        list.id = 'rpgm-filter-options-' + (++sequence);
        input.setAttribute('list', list.id);
        const refresh = () => {
            list.replaceChildren();
            (options.get(select.value) || []).forEach(value => {
                const option = document.createElement('option');
                option.value = value;
                list.append(option);
            });
            input.placeholder = 'Enter or select a value...';
        };
        select.addEventListener('change', () => { input.value = ''; refresh(); });
        const label = document.createElement('label');
        label.className = 'form-check-label text-nowrap';
        const not = document.createElement('input');
        not.type = 'checkbox';
        not.className = 'form-check-input me-1';
        not.value = 'true';
        not.checked = excluded;
        label.append(not, ' NOT');
        const remove = document.createElement('button');
        remove.type = 'button';
        remove.className = 'btn rpgm-btn-gold';
        remove.setAttribute('aria-label', 'Remove filter');
        remove.textContent = '×';
        remove.addEventListener('click', () => { row.remove(); update(); });
        row.append(select, input, list, label, remove);
        rows.append(row);
        refresh();
        update();
    };
    let sequence = 0;
    for (let i = 0; i < 12; i++) {
        const field = saved.get(`row_field_${i}`);
        if (field && availableFields().includes(field)) {
            addRow(field, saved.get(`row_value_${i}`) || '', saved.get(`row_not_${i}`) === 'true');
        }
    }
    add.addEventListener('click', () => addRow());
    category?.addEventListener('change', () => { rows.replaceChildren(); update(); });
    update();
});
