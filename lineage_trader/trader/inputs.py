"""입력 백엔드. dry_run 이면 실제 입력 없이 로그만 남긴다."""
from __future__ import annotations

import logging
import random
import time

log = logging.getLogger("input")


class Input:
    def __init__(self, dry_run: bool, delay_min: float, delay_max: float):
        self.dry_run = dry_run
        self.dmin, self.dmax = delay_min, delay_max
        self._pg = None
        if not dry_run:
            import pyautogui
            pyautogui.FAILSAFE = True  # 마우스를 화면 모서리로 던지면 즉시 중단
            self._pg = pyautogui

    def pause(self, scale: float = 1.0) -> None:
        time.sleep(random.uniform(self.dmin, self.dmax) * scale)

    def click(self, x: int, y: int) -> None:
        jx, jy = x + random.randint(-2, 2), y + random.randint(-2, 2)
        log.info("click (%d,%d)", jx, jy)
        if self._pg:
            self._pg.moveTo(jx, jy, duration=random.uniform(0.08, 0.25))
            self._pg.click()
        self.pause()

    def press(self, key: str) -> None:
        log.info("press %s", key)
        if self._pg:
            self._pg.press(key)
        self.pause()

    def type(self, text: str) -> None:
        log.info("type %s", text)
        if self._pg:
            self._pg.write(text, interval=random.uniform(0.04, 0.12))
        self.pause()
