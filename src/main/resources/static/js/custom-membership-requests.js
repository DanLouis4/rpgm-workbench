/**
 * RPGM Workbench
 * Selects the incoming or outgoing membership request tab when a card opens its modal.
 */

"use strict";

// Open the tab corresponding to the clicked card indicator.
document.addEventListener("show.bs.modal", function (event) {
    if (!event.target.classList.contains("rpgm-request-modal")) return;
    const direction = event.relatedTarget?.dataset.requestTab || "Incoming";
    const tab = Array.from(event.target.querySelectorAll("[data-request-direction]"))
        .find(button => button.dataset.requestDirection === direction);
    if (tab) bootstrap.Tab.getOrCreateInstance(tab).show();
});
