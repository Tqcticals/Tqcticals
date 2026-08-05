"""Icon registry -- every sprite in the pack declares itself here."""

from __future__ import annotations

_ICONS = []
_SEEN = set()


def icon(category, label, bleed=False):
    """Decorator: register a drawing function as a named pack icon.

    `bleed=True` marks a full-frame tile (the world blocks) rather than a
    centred item icon -- the build validator applies different rules to each.
    """

    def deco(fn):
        key = fn.__name__
        if key in _SEEN:
            raise ValueError(f"duplicate icon key: {key}")
        _SEEN.add(key)
        _ICONS.append(
            {"key": key, "label": label, "category": category, "fn": fn,
             "bleed": bleed}
        )
        return fn

    return deco


def all_icons():
    return list(_ICONS)


def categories():
    seen, out = set(), []
    for it in _ICONS:
        if it["category"] not in seen:
            seen.add(it["category"])
            out.append(it["category"])
    return out
