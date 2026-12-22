// The caller also checks the top-level origin before and after this read.
// No event handlers, native bridge, writes, cookies, form fields or storage.
(() => {
    if (location.origin !== 'https://translate.proton.me' ||
        window !== window.top || document.visibilityState !== 'visible') return null;
    const results = document.querySelectorAll(
        'section.translate-text__pane[aria-busy="false"] p.translate-text__output');
    const target = document.querySelector(
        '.translate-languages__side--target .translate-languages__current .text-ellipsis');
    if (!target || results.length !== 1) return null;
    const result = results[0];
    if (!result.getClientRects().length ||
        result.closest('[hidden],[aria-hidden="true"]') ||
        result.matches('.lumo-color-glyph-disabled,.lumo-color-glyph-mid') ||
        document.querySelector('.lumo-dictation-control--active')) return null;
    const label = target.textContent.trim();
    const text = result.innerText.trim();
    if (!label || label.length > 80 || !text || text.length > 32000) return null;
    return [label, (document.documentElement.lang || 'en').slice(0, 24), text];
})()
