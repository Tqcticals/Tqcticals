"""Block registry -- every tile in the pack declares itself here."""

from __future__ import annotations

_ICONS = []
_SEEN = set()


def icon(category, label):
    """Decorator: register a drawing function as a named block."""

    def deco(fn):
        key = fn.__name__
        if key in _SEEN:
            raise ValueError(f"duplicate icon key: {key}")
        _SEEN.add(key)
        _ICONS.append(
            {"key": key, "label": label, "category": category, "fn": fn}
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
