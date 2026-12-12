package com.futbolencasa.tv.web

object TvLayoutStyleScript {

    val APPLY_TV_LAYOUT_FIX_JS: String = """
        (function() {
            try {
                if (document.fullscreenElement || document.webkitFullscreenElement) {
                    return 'FULLSCREEN';
                }

                var root = document.body || document.documentElement;
                if (!root) {
                    return 'NO_ROOT';
                }

                function rectsOverlap(a, b) {
                    if (!a || !b || a.width <= 0 || a.height <= 0 || b.width <= 0 || b.height <= 0) {
                        return false;
                    }
                    return !(a.right <= b.left + 1 ||
                        a.left >= b.right - 1 ||
                        a.bottom <= b.top + 1 ||
                        a.top >= b.bottom - 1);
                }

                var unfixedHeaderHeight = 0;
                var headerNodes = document.querySelectorAll('header, nav, [role="banner"]');
                var headerRects = [];
                for (var i = 0; i < headerNodes.length; i++) {
                    var h = headerNodes[i];
                    var hs = window.getComputedStyle(h);
                    var hr = h.getBoundingClientRect();
                    if (hr.width >= window.innerWidth * 0.45 && hr.height >= 24 && hr.height <= 150) {
                        if ((hs.position === 'fixed' || hs.position === 'sticky') && hr.top <= 20) {
                            h.style.setProperty('position', 'static', 'important');
                            h.style.setProperty('top', 'auto', 'important');
                            h.style.setProperty('left', 'auto', 'important');
                            h.style.setProperty('right', 'auto', 'important');
                            h.style.setProperty('transform', 'none', 'important');
                            h.style.setProperty('z-index', '1', 'important');
                            if (hr.height > unfixedHeaderHeight) {
                                unfixedHeaderHeight = hr.height;
                            }
                        }
                        headerRects.push(h.getBoundingClientRect());
                    }
                }

                if (unfixedHeaderHeight > 0 && document.body) {
                    var bodyPaddingTop = parseFloat(window.getComputedStyle(document.body).paddingTop) || 0;
                    if (bodyPaddingTop >= 36 && bodyPaddingTop <= unfixedHeaderHeight + 36) {
                        document.body.style.setProperty('padding-top', '0px', 'important');
                    }
                }

                function normalizeFlowBox(el, extraMarginBottom) {
                    var cs = window.getComputedStyle(el);
                    var mt = parseFloat(cs.marginTop) || 0;
                    var mb = parseFloat(cs.marginBottom) || 0;
                    var topVal = cs.top;
                    var isOutOfFlow = cs.position === 'fixed' || cs.position === 'absolute' || cs.position === 'sticky';
                    var hasNegativeMargin = mt < 0 || mb < 0;
                    var hasTopOffset = topVal && topVal !== 'auto' && topVal !== '0px';
                    var hasTransform = cs.transform && cs.transform !== 'none';

                    if (isOutOfFlow || hasNegativeMargin || hasTopOffset || hasTransform) {
                        if (isOutOfFlow || hasTopOffset) {
                            el.style.setProperty('position', 'relative', 'important');
                            el.style.setProperty('top', 'auto', 'important');
                            el.style.setProperty('bottom', 'auto', 'important');
                            el.style.setProperty('left', 'auto', 'important');
                            el.style.setProperty('right', 'auto', 'important');
                        }
                        if (mt < 0) {
                            el.style.setProperty('margin-top', '6px', 'important');
                        }
                        if (mb < extraMarginBottom) {
                            el.style.setProperty('margin-bottom', extraMarginBottom + 'px', 'important');
                        }
                        if (hasTransform) {
                            el.style.setProperty('transform', 'none', 'important');
                        }
                    }
                }

                var actionSelector = 'button, a, [role="button"]';
                var candidates = document.querySelectorAll(actionSelector);
                var fixedAny = false;

                for (var j = 0; j < candidates.length; j++) {
                    var btn = candidates[j];
                    var txt = (btn.innerText || btn.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                    if (txt.indexOf('bloquear anuncios') === -1 && txt.indexOf('pantalla completa') === -1) {
                        continue;
                    }

                    var container = btn;
                    while (container.parentElement &&
                        container.parentElement !== document.body &&
                        container.parentElement !== document.documentElement) {
                        var parent = container.parentElement;
                        if (parent.querySelector('video, iframe')) {
                            break;
                        }
                        var pr = parent.getBoundingClientRect();
                        if (pr.height > 170) {
                            break;
                        }
                        container = parent;
                    }

                    var cr = container.getBoundingClientRect();
                    var containerStyle = window.getComputedStyle(container);
                    var overlapsHeader = false;
                    for (var k = 0; k < headerRects.length; k++) {
                        if (rectsOverlap(cr, headerRects[k])) {
                            overlapsHeader = true;
                            break;
                        }
                    }
                    var negativeMargin = (parseFloat(containerStyle.marginTop) || 0) < 0;
                    var positioned = containerStyle.position === 'fixed' || containerStyle.position === 'absolute';

                    var node = btn;
                    while (node && node !== document.body) {
                        normalizeFlowBox(node, 6);
                        if (node === container) {
                            break;
                        }
                        node = node.parentElement;
                    }

                    if (overlapsHeader || negativeMargin || positioned) {
                        container.style.setProperty('position', 'relative', 'important');
                        container.style.setProperty('top', 'auto', 'important');
                        container.style.setProperty('left', 'auto', 'important');
                        container.style.setProperty('margin-top', '10px', 'important');
                        container.style.setProperty('margin-bottom', '10px', 'important');
                        container.style.setProperty('transform', 'none', 'important');
                        container.style.setProperty('z-index', '2', 'important');
                        container.style.setProperty('clear', 'both', 'important');
                        fixedAny = true;
                    }
                }

                var textNodes = document.querySelectorAll('p, div, span, small');
                for (var t = 0; t < textNodes.length; t++) {
                    var tn = textNodes[t];
                    if (tn.querySelector('video, iframe')) {
                        continue;
                    }
                    var tText = (tn.innerText || '').replace(/\s+/g, ' ').trim().toLowerCase();
                    if (tText.indexOf('inicia el v') === 0 && tText.indexOf('bloquear anuncios') !== -1 && tText.length < 120) {
                        normalizeFlowBox(tn, 8);
                        tn.style.setProperty('position', 'relative', 'important');
                        tn.style.setProperty('z-index', '2', 'important');
                    }
                }

                return fixedAny ? 'FIXED' : 'SCANNED';
            } catch (e) {
                return 'ERR';
            }
        })();
    """.trimIndent()

    val APPLY_MODAL_VIDEO_TRANSPARENCY_JS: String = """
        (function() {
            try {
                var head = document.head || document.documentElement;
                if (head && !document.getElementById('fec-firetv-video-style')) {
                    var style = document.createElement('style');
                    style.id = 'fec-firetv-video-style';
                    style.textContent = 'html, body { scroll-behavior: auto !important; } video, iframe[allowfullscreen], iframe#player, iframe#ag-modal-frame { background: transparent !important; background-color: transparent !important; background-image: none !important; border-radius: 0 !important; box-shadow: none !important; filter: none !important; clip-path: none !important; }';
                    head.appendChild(style);
                }

                var hintPattern = /modal|popup|overlay|backdrop|player|repro|embed|video|stream/i;
                if (!window.__fecModalBgCleared) {
                    window.__fecModalBgCleared = [];
                }
                if (!window.__fecModalHiddenSiblings) {
                    window.__fecModalHiddenSiblings = [];
                }

                function clearBg(el) {
                    if (!el) {
                        return false;
                    }
                    var cs = window.getComputedStyle(el);
                    var isRootNode = (el === document.body || el === document.documentElement);
                    var hasColor = cs.backgroundColor !== 'rgba(0, 0, 0, 0)' && cs.backgroundColor !== 'transparent';
                    var hasImage = cs.backgroundImage && cs.backgroundImage !== 'none';
                    var hasBlur = cs.backdropFilter && cs.backdropFilter !== 'none';
                    var hasRadius = cs.borderRadius && cs.borderRadius !== '0px';
                    var hasShadow = cs.boxShadow && cs.boxShadow !== 'none';
                    var hasClip = cs.clipPath && cs.clipPath !== 'none';
                    var hasTransform = cs.transform && cs.transform !== 'none';
                    var hasHiddenOverflow = !isRootNode && (cs.overflow === 'hidden' || cs.overflowX === 'hidden' || cs.overflowY === 'hidden');

                    if (!hasColor && !hasImage && !hasBlur && !hasRadius && !hasShadow && !hasClip && !hasTransform && !hasHiddenOverflow) {
                        return false;
                    }
                    if (!el.dataset || el.dataset.fecBgSaved !== '1') {
                        if (el.dataset) {
                            el.dataset.fecBgSaved = '1';
                        }
                        window.__fecModalBgCleared.push({
                            el: el,
                            bgColor: el.style.getPropertyValue('background-color'),
                            bgColorPrio: el.style.getPropertyPriority('background-color'),
                            bgImage: el.style.getPropertyValue('background-image'),
                            bgImagePrio: el.style.getPropertyPriority('background-image'),
                            backdrop: el.style.getPropertyValue('backdrop-filter'),
                            backdropPrio: el.style.getPropertyPriority('backdrop-filter'),
                            webkitBackdrop: el.style.getPropertyValue('-webkit-backdrop-filter'),
                            webkitBackdropPrio: el.style.getPropertyPriority('-webkit-backdrop-filter'),
                            borderRadius: el.style.getPropertyValue('border-radius'),
                            borderRadiusPrio: el.style.getPropertyPriority('border-radius'),
                            boxShadow: el.style.getPropertyValue('box-shadow'),
                            boxShadowPrio: el.style.getPropertyPriority('box-shadow'),
                            clipPath: el.style.getPropertyValue('clip-path'),
                            clipPathPrio: el.style.getPropertyPriority('clip-path'),
                            transform: el.style.getPropertyValue('transform'),
                            transformPrio: el.style.getPropertyPriority('transform'),
                            overflow: el.style.getPropertyValue('overflow'),
                            overflowPrio: el.style.getPropertyPriority('overflow'),
                            clearOverflow: !isRootNode
                        });
                    }
                    if (hasColor) {
                        el.style.setProperty('background-color', 'transparent', 'important');
                    }
                    if (hasImage) {
                        el.style.setProperty('background-image', 'none', 'important');
                    }
                    if (hasBlur) {
                        el.style.setProperty('backdrop-filter', 'none', 'important');
                        el.style.setProperty('-webkit-backdrop-filter', 'none', 'important');
                    }
                    if (hasRadius) {
                        el.style.setProperty('border-radius', '0', 'important');
                    }
                    if (hasShadow) {
                        el.style.setProperty('box-shadow', 'none', 'important');
                    }
                    if (hasClip) {
                        el.style.setProperty('clip-path', 'none', 'important');
                    }
                    if (hasTransform) {
                        el.style.setProperty('transform', 'none', 'important');
                    }
                    if (hasHiddenOverflow) {
                        el.style.setProperty('overflow', 'visible', 'important');
                    }
                    return true;
                }

                function restoreProp(el, name, val, prio) {
                    if (val) {
                        el.style.setProperty(name, val, prio || '');
                    } else {
                        el.style.removeProperty(name);
                    }
                }

                function hideSiblingsOutside(modalRoot) {
                    var cur = modalRoot;
                    while (cur && cur !== document.body && cur.parentElement) {
                        var parent = cur.parentElement;
                        var children = parent.children;
                        for (var i = 0; i < children.length; i++) {
                            var sib = children[i];
                            if (!sib || sib === cur || sib.id === 'fec-fs-trigger') {
                                continue;
                            }
                            var tag = sib.tagName;
                            if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'LINK') {
                                continue;
                            }
                            if (sib.dataset && sib.dataset.fecVisHidden === '1') {
                                continue;
                            }
                            if (sib.dataset) {
                                sib.dataset.fecVisHidden = '1';
                            }
                            window.__fecModalHiddenSiblings.push({
                                el: sib,
                                val: sib.style.getPropertyValue('visibility'),
                                prio: sib.style.getPropertyPriority('visibility')
                            });
                            sib.style.setProperty('visibility', 'hidden', 'important');
                        }
                        cur = parent;
                    }
                }

                function restoreModalState() {
                    var hiddenList = window.__fecModalHiddenSiblings;
                    if (hiddenList && hiddenList.length) {
                        for (var h = 0; h < hiddenList.length; h++) {
                            var hEntry = hiddenList[h];
                            if (!hEntry || !hEntry.el) {
                                continue;
                            }
                            if (hEntry.el.dataset) {
                                delete hEntry.el.dataset.fecVisHidden;
                            }
                            restoreProp(hEntry.el, 'visibility', hEntry.val, hEntry.prio);
                        }
                        window.__fecModalHiddenSiblings = [];
                    }
                    var list = window.__fecModalBgCleared;
                    if (list && list.length) {
                        for (var r = 0; r < list.length; r++) {
                            var entry = list[r];
                            if (!entry || !entry.el) {
                                continue;
                            }
                            if (entry.el.dataset) {
                                delete entry.el.dataset.fecBgSaved;
                            }
                            restoreProp(entry.el, 'background-color', entry.bgColor, entry.bgColorPrio);
                            restoreProp(entry.el, 'background-image', entry.bgImage, entry.bgImagePrio);
                            restoreProp(entry.el, 'backdrop-filter', entry.backdrop, entry.backdropPrio);
                            restoreProp(entry.el, '-webkit-backdrop-filter', entry.webkitBackdrop, entry.webkitBackdropPrio);
                            restoreProp(entry.el, 'border-radius', entry.borderRadius, entry.borderRadiusPrio);
                            restoreProp(entry.el, 'box-shadow', entry.boxShadow, entry.boxShadowPrio);
                            restoreProp(entry.el, 'clip-path', entry.clipPath, entry.clipPathPrio);
                            restoreProp(entry.el, 'transform', entry.transform, entry.transformPrio);
                            if (entry.clearOverflow) {
                                restoreProp(entry.el, 'overflow', entry.overflow, entry.overflowPrio);
                            }
                        }
                        window.__fecModalBgCleared = [];
                    }
                    var overflowSaved = window.__fecModalOverflowSaved;
                    window.__fecModalOverflowSaved = null;
                    if (overflowSaved) {
                        if (document.documentElement) {
                            restoreProp(document.documentElement, 'overflow', overflowSaved.htmlVal, overflowSaved.htmlPrio);
                        }
                        if (document.body) {
                            restoreProp(document.body, 'overflow', overflowSaved.bodyVal, overflowSaved.bodyPrio);
                        }
                    }
                    var savedScroll = window.__fecModalSavedScroll;
                    window.__fecModalSavedScroll = null;
                    if (savedScroll && (savedScroll.x > 0 || savedScroll.y > 0)) {
                        try {
                            window.scrollTo({ left: savedScroll.x, top: savedScroll.y, behavior: 'instant' });
                        } catch (e) {
                            window.scrollTo(savedScroll.x, savedScroll.y);
                        }
                    }
                }

                function scanModalVideo() {
                    var vw = window.innerWidth || 1920;
                    var vh = window.innerHeight || 1080;
                    var mediaNodes = document.querySelectorAll('video, iframe');
                    var modalActive = false;
                    var fixedModalRoot = null;
                    var fullViewportActive = false;
                    var clearedAny = false;

                    for (var i = 0; i < mediaNodes.length; i++) {
                        var m = mediaNodes[i];
                        var mcs = window.getComputedStyle(m);
                        if (mcs.display === 'none' || mcs.visibility === 'hidden') {
                            continue;
                        }
                        var mr = m.getBoundingClientRect();
                        if (mr.width < 200 || mr.height < 120) {
                            continue;
                        }
                        if (clearBg(m)) {
                            clearedAny = true;
                        }
                        var isFullViewport = mr.width >= vw * 0.90 && mr.height >= vh * 0.90;
                        var node = m.parentElement;
                        var hasFixedModal = false;
                        var outerFixed = null;
                        var hasModalHint = false;
                        var ancestors = [];
                        while (node) {
                            ancestors.push(node);
                            var ncs = window.getComputedStyle(node);
                            var meta = ((node.id || '') + ' ' + (typeof node.className === 'string' ? node.className : ''));
                            if (node !== document.body && node !== document.documentElement) {
                                if (ncs.position === 'fixed') {
                                    hasFixedModal = true;
                                    outerFixed = node;
                                }
                                if (hintPattern.test(meta)) {
                                    hasModalHint = true;
                                }
                            }
                            node = node.parentElement;
                        }
                        var isFixedModalNotStaticFullViewport = hasFixedModal && !isFullViewport;
                        if (isFixedModalNotStaticFullViewport || hasModalHint || isFullViewport) {
                            for (var j = 0; j < ancestors.length; j++) {
                                var anc = ancestors[j];
                                if (anc === document.body || anc === document.documentElement) {
                                    if (isFixedModalNotStaticFullViewport || isFullViewport) {
                                        if (clearBg(anc)) {
                                            clearedAny = true;
                                        }
                                    }
                                    continue;
                                }
                                var acs = window.getComputedStyle(anc);
                                var ameta = ((anc.id || '') + ' ' + (typeof anc.className === 'string' ? anc.className : ''));
                                if (acs.position === 'fixed' || acs.position === 'absolute' || hintPattern.test(ameta) || isFullViewport || j < 3) {
                                    if (clearBg(anc)) {
                                        clearedAny = true;
                                    }
                                }
                            }
                        }
                        if (isFixedModalNotStaticFullViewport) {
                            modalActive = true;
                            if (!fixedModalRoot && outerFixed) {
                                fixedModalRoot = outerFixed;
                            }
                        } else if (isFullViewport) {
                            fullViewportActive = true;
                        }
                    }

                    if (modalActive) {
                        if (fixedModalRoot) {
                            hideSiblingsOutside(fixedModalRoot);
                        }
                        var sx = window.scrollX || window.pageXOffset || 0;
                        var sy = window.scrollY || window.pageYOffset || 0;
                        if (!window.__fecModalSavedScroll && (sx > 0 || sy > 0)) {
                            window.__fecModalSavedScroll = { x: sx, y: sy };
                        }
                        if (!window.__fecModalOverflowSaved) {
                            window.__fecModalOverflowSaved = {
                                htmlVal: document.documentElement ? document.documentElement.style.getPropertyValue('overflow') : '',
                                htmlPrio: document.documentElement ? document.documentElement.style.getPropertyPriority('overflow') : '',
                                bodyVal: document.body ? document.body.style.getPropertyValue('overflow') : '',
                                bodyPrio: document.body ? document.body.style.getPropertyPriority('overflow') : ''
                            };
                        }
                        if (document.documentElement) {
                            document.documentElement.style.setProperty('overflow', 'hidden', 'important');
                            document.documentElement.style.setProperty('scroll-behavior', 'auto', 'important');
                            document.documentElement.scrollTop = 0;
                        }
                        if (document.body) {
                            document.body.style.setProperty('overflow', 'hidden', 'important');
                            document.body.scrollTop = 0;
                        }
                        try {
                            window.scrollTo({ left: 0, top: 0, behavior: 'instant' });
                        } catch (e) {
                            window.scrollTo(0, 0);
                        }
                        return 'MODAL_ACTIVE';
                    }

                    if (!fullViewportActive &&
                        ((window.__fecModalBgCleared && window.__fecModalBgCleared.length > 0) ||
                            (window.__fecModalHiddenSiblings && window.__fecModalHiddenSiblings.length > 0))
                    ) {
                        restoreModalState();
                        return 'MODAL_RESTORED';
                    }

                    if (fullViewportActive) {
                        return 'FULL_VIEWPORT_CLEARED';
                    }
                    return clearedAny ? 'TRANSPARENT_CLEARED' : 'TRANSPARENT_OK';
                }

                var scanResult = scanModalVideo();

                if (!window.__fecModalTransparencyObserverInstalled && document.documentElement && typeof MutationObserver !== 'undefined') {
                    window.__fecModalTransparencyObserverInstalled = true;
                    var pendingTimer = null;
                    var observer = new MutationObserver(function() {
                        if (pendingTimer) {
                            return;
                        }
                        pendingTimer = setTimeout(function() {
                            pendingTimer = null;
                            try {
                                scanModalVideo();
                            } catch (e) {}
                        }, 120);
                    });
                    observer.observe(document.documentElement, {
                        childList: true,
                        subtree: true,
                        attributes: true,
                        attributeFilter: ['class', 'style']
                    });
                }

                return scanResult;
            } catch (e) {
                return 'ERR';
            }
        })();
    """.trimIndent()
}
