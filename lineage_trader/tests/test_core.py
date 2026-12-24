import cv2
import numpy as np
import pytest

from trader import config
from trader.bot import decide
from trader.vision import read_digits


def test_decide():
    assert decide(800, 900, 1200) == "buy"
    assert decide(1300, 900, 1200) == "sell"
    assert decide(1000, 900, 1200) == "hold"
    assert decide(None, 900, 1200) == "hold"          # 판독 실패
    assert decide(800, 900, 1200, spent=95, budget=100) == "hold"  # 예산 초과


def test_config_rejects_loss_making_watch():
    cfg = {"market": {"watch": [{"name": "x", "buy_below": 1200, "sell_above": 900}]}}
    with pytest.raises(ValueError):
        config.validate(cfg)


def test_example_config_valid():
    config.load("config.example.json")


def test_read_digits():
    rng = np.random.default_rng(0)
    digits = {d: rng.integers(0, 255, (10, 6, 3), dtype=np.uint8) for d in range(10)}
    roi = np.zeros((14, 60, 3), np.uint8)
    for i, d in enumerate([1, 2, 5, 0]):
        roi[2:12, 4 + i * 8:10 + i * 8] = digits[d]
    assert read_digits(roi, digits, 0.95) == 1250
