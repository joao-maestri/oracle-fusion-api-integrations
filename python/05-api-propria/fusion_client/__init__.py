"""Cliente Python para integrar com o Oracle Fusion Cloud ERP direto nas APIs, sem OIC."""

from .client import FusionClient, FusionConfig, FusionError

__all__ = ["FusionClient", "FusionConfig", "FusionError"]
