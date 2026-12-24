"""스텝 실행기: 설정의 steps 목록을 순서대로 수행."""
from __future__ import annotations

import logging
import time

from .inputs import Input
from .vision import Screen

log = logging.getLogger("runner")


class Runner:
    def __init__(self, screen: Screen, inp: Input, stop_check, retries: int = 3):
        self.screen, self.inp, self.stopped, self.retries = screen, inp, stop_check, retries

    def run(self, steps: list[dict], **ctx) -> bool:
        """모든 스텝 성공 시 True. 템플릿을 못 찾으면 재시도 후 False(이후 스텝 중단)."""
        for s in steps:
            if self.stopped():
                return False
            if not self._do(s, ctx):
                log.warning("스텝 실패로 중단: %s", s)
                return False
        return True

    def _do(self, s: dict, ctx: dict) -> bool:
        act = s["do"]
        if act == "wait":
            time.sleep(s["sec"])
        elif act == "press":
            self.inp.press(s["key"])
        elif act == "type":
            self.inp.type(s["text"].format(**ctx))
        elif act == "click_xy":
            x, y = s["x"], s["y"]
            rect = self.screen.window_rect()
            ox, oy = (rect[0], rect[1]) if rect else (0, 0)
            self.inp.click(ox + x, oy + y)
        elif act == "click_template":
            for _ in range(self.retries):
                if self.stopped():
                    return False
                if self.inp.dry_run:  # 드라이런: 화면 없이 흐름만 검증
                    log.info("[dry] click_template %s", s["template"])
                    return True
                pos = self.screen.find(s["template"])
                if pos:
                    self.inp.click(*pos)
                    return True
                time.sleep(0.5)
            return False
        return True
