"""화면 캡처 + 템플릿 매칭 + 숫자 인식 (메모리/패킷 접근 없음, 화면만 사용)."""
from __future__ import annotations

from pathlib import Path

import cv2
import numpy as np


class Screen:
    def __init__(self, templates_dir: str | Path, threshold: float = 0.85, window_title: str | None = None):
        self.dir = Path(templates_dir)
        self.threshold = threshold
        self.window_title = window_title
        self._cache: dict[str, np.ndarray] = {}

    # ---- 캡처 ----
    def window_rect(self) -> tuple[int, int, int, int] | None:
        """(left, top, width, height). 창을 못 찾으면 None → 전체 화면 사용."""
        if not self.window_title:
            return None
        try:
            import pygetwindow as gw
            wins = gw.getWindowsWithTitle(self.window_title)
            if wins:
                w = wins[0]
                return w.left, w.top, w.width, w.height
        except Exception:
            pass
        return None

    def grab(self) -> tuple[np.ndarray, tuple[int, int]]:
        """BGR 이미지와 (offset_x, offset_y)."""
        import mss
        with mss.mss() as sct:
            rect = self.window_rect()
            mon = ({"left": rect[0], "top": rect[1], "width": rect[2], "height": rect[3]}
                   if rect else sct.monitors[1])
            img = np.array(sct.grab(mon))[:, :, :3]
            return img, (mon["left"], mon["top"])

    # ---- 템플릿 ----
    def template(self, name: str) -> np.ndarray:
        if name not in self._cache:
            p = self.dir / name
            img = cv2.imread(str(p), cv2.IMREAD_COLOR)
            if img is None:
                raise FileNotFoundError(f"템플릿 없음: {p}")
            self._cache[name] = img
        return self._cache[name]

    def find(self, name: str, frame: np.ndarray | None = None, offset=(0, 0)) -> tuple[int, int] | None:
        """템플릿 중심의 화면 절대좌표. 없으면 None."""
        if frame is None:
            frame, offset = self.grab()
        t = self.template(name)
        res = cv2.matchTemplate(frame, t, cv2.TM_CCOEFF_NORMED)
        _, score, _, loc = cv2.minMaxLoc(res)
        if score < self.threshold:
            return None
        h, w = t.shape[:2]
        return offset[0] + loc[0] + w // 2, offset[1] + loc[1] + h // 2

    # ---- 숫자 읽기 ----
    def read_number(self, region: list[int], frame: np.ndarray | None = None, offset=(0, 0)) -> int | None:
        """region=[x,y,w,h](창 기준)에서 templates/digits/0~9.png 로 숫자를 읽는다."""
        if frame is None:
            frame, offset = self.grab()
        x, y, w, h = region
        return read_digits(frame[y:y + h, x:x + w], self._digit_templates(), self.threshold)

    def _digit_templates(self) -> dict[int, np.ndarray]:
        return {d: self.template(f"digits/{d}.png") for d in range(10)}


def read_digits(roi: np.ndarray, digits: dict[int, np.ndarray], threshold: float = 0.85) -> int | None:
    """ROI 안에서 숫자 템플릿을 모두 찾아 x 순서대로 이어 붙인다."""
    hits: list[tuple[int, int, float]] = []  # (x, digit, score)
    for d, t in digits.items():
        if roi.shape[0] < t.shape[0] or roi.shape[1] < t.shape[1]:
            continue
        res = cv2.matchTemplate(roi, t, cv2.TM_CCOEFF_NORMED)
        ys, xs = np.where(res >= threshold)
        for x, y in zip(xs, ys):
            hits.append((int(x), d, float(res[y, x])))
    if not hits:
        return None
    hits.sort()
    kept: list[tuple[int, int, float]] = []  # 겹치는 후보 중 최고점만 유지
    min_gap = min(t.shape[1] for t in digits.values()) * 0.6
    for h in hits:
        if kept and h[0] - kept[-1][0] < min_gap:
            if h[2] > kept[-1][2]:
                kept[-1] = h
        else:
            kept.append(h)
    return int("".join(str(d) for _, d, _ in kept))
