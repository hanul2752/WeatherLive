"""실행: python main.py [config.json]   (종료 F12, 일시정지 F11)"""
from __future__ import annotations

import argparse
import logging
import threading

from trader import config as cfgmod
from trader.bot import Bot
from trader.inputs import Input
from trader.runner import Runner
from trader.vision import Screen


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("config", nargs="?", default="config.json")
    ap.add_argument("--live", action="store_true", help="실제 입력 수행 (기본은 dry_run 설정 따름)")
    a = ap.parse_args()
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(name)s %(message)s")

    cfg = cfgmod.load(a.config)
    if a.live:
        cfg["dry_run"] = False

    stop, pause = threading.Event(), threading.Event()
    try:
        import keyboard
        keyboard.add_hotkey(cfg["kill_key"], stop.set)
        keyboard.add_hotkey(cfg["pause_key"], lambda: pause.clear() if pause.is_set() else pause.set())
    except Exception as e:  # 리눅스 비루트 등
        logging.warning("핫키 등록 실패(%s) — Ctrl+C 로 종료하세요", e)

    screen = Screen("templates", cfg["threshold"], cfg.get("window_title"))
    inp = Input(cfg["dry_run"], cfg["delay"]["min"], cfg["delay"]["max"])
    bot = Bot(cfg, screen, Runner(screen, inp, stop.is_set), stop.is_set, pause.is_set)
    logging.info("시작 (dry_run=%s) — 종료 %s / 일시정지 %s", cfg["dry_run"], cfg["kill_key"], cfg["pause_key"])
    try:
        bot.run_forever()
    except KeyboardInterrupt:
        stop.set()


if __name__ == "__main__":
    main()
