"""Icon modules. Importing this package registers every sprite in the pack."""

from importlib import import_module
import pkgutil

MODULES = []
for _m in pkgutil.iter_modules(__path__):
    if not _m.name.startswith("_"):
        import_module(f"{__name__}.{_m.name}")
        MODULES.append(_m.name)
