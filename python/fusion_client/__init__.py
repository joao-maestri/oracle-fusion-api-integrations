"""Cliente Python para integrar com o Oracle Fusion Cloud ERP direto nas APIs, sem OIC."""

from .client import FusionClient, FusionConfig, FusionError
from . import erp, bip

__all__ = ["FusionClient", "FusionConfig", "FusionError", "erp", "bip"]
