/**
 * RPGM Workbench
 * Maintains cumulative role privileges in administrative account controls.
 */

// Keep privilege checkboxes consistent with the cumulative role hierarchy.
document.querySelectorAll('.privilege-gd, .privilege-gm').forEach(function (checkbox) {
    checkbox.addEventListener('change', function () {
        const row = checkbox.closest('tr');
        const gd = row.querySelector('.privilege-gd');
        const gm = row.querySelector('.privilege-gm');
        if (checkbox === gd && gd.checked) gm.checked = true;
        if (checkbox === gm && !gm.checked) gd.checked = false;
        row.querySelector('input[name="maxRole"]').value = gd.checked ? 'GAME_DESIGNER' : (gm.checked ? 'GAME_MASTER' : 'PLAYER');
    });
});
