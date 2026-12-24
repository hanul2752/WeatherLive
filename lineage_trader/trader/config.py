"""설정 로드/검증."""
from __future__ import annotations

import json
from pathlib import Path

ACTIONS = {"click_template", "click_xy", "press", "type", "wait"}


def load(path: str | Path) -> dict:
    cfg = json.loads(Path(path).read_text(encoding="utf-8"))
    validate(cfg)
    return cfg


def _check_steps(steps: list, where: str) -> None:
    for i, s in enumerate(steps):
        if s.get("do") not in ACTIONS:
            raise ValueError(f"{where}[{i}]: 알 수 없는 동작 {s.get('do')!r} (가능: {sorted(ACTIONS)})")


def validate(cfg: dict) -> None:
    shop = cfg.get("shop", {})
    for key in ("open_steps", "confirm_steps"):
        _check_steps(shop.get(key, []), f"shop.{key}")
    for it in shop.get("items", []):
        if it["price"] <= 0 or it.get("qty", 1) <= 0:
            raise ValueError(f"{it['name']}: 가격/수량은 1 이상이어야 합니다")
        _check_steps(it.get("steps", []), f"shop.items[{it['name']}].steps")
    for w in cfg.get("market", {}).get("watch", []):
        if w["buy_below"] >= w["sell_above"]:
            raise ValueError(f"{w['name']}: buy_below 는 sell_above 보다 작아야 합니다 (손실 방지)")
        _check_steps(w.get("buy_steps", []), f"market.{w['name']}.buy_steps")
        _check_steps(w.get("sell_steps", []), f"market.{w['name']}.sell_steps")
