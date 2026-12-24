"""상점 운영 + 시세 감시 매매 로직."""
from __future__ import annotations

import logging
import time

from .runner import Runner
from .vision import Screen

log = logging.getLogger("bot")


class Bot:
    def __init__(self, cfg: dict, screen: Screen, runner: Runner, stop_check, paused_check):
        self.cfg, self.screen, self.runner = cfg, screen, runner
        self.stopped, self.paused = stop_check, paused_check
        self._last_shop = 0.0
        self._last_poll = 0.0
        self.stats = {"shop_opens": 0, "buys": 0, "sells": 0, "spent": 0}

    # ---- 개인상점 ----
    def tick_shop(self) -> None:
        sc = self.cfg.get("shop", {})
        if not sc.get("enabled") or time.time() - self._last_shop < sc["reopen_interval_sec"]:
            return
        log.info("상점 (재)등록 시작")
        ok = self.runner.run(sc.get("open_steps", []))
        for it in sc.get("items", []):
            if not ok:
                break
            ok = self.runner.run(it["steps"], price=it["price"], qty=it.get("qty", 1))
        ok = ok and self.runner.run(sc.get("confirm_steps", []))
        self._last_shop = time.time()  # 실패해도 재시도 간격 유지(무한 클릭 방지)
        if ok:
            self.stats["shop_opens"] += 1
            log.info("상점 등록 완료")

    # ---- 시세 감시 ----
    def tick_market(self) -> None:
        mc = self.cfg.get("market", {})
        if not mc.get("enabled") or time.time() - self._last_poll < mc["poll_sec"]:
            return
        self._last_poll = time.time()
        budget = mc.get("max_spend_per_cycle", 0)
        spent = 0
        for w in mc.get("watch", []):
            if self.stopped():
                return
            frame, off = self.screen.grab()
            price = self.screen.read_number(w.get("price_region", mc["price_region"]), frame, off)
            action = decide(price, w["buy_below"], w["sell_above"], spent, budget)
            log.info("%s 시세=%s → %s", w["name"], price, action)
            if action == "buy" and self.runner.run(w["buy_steps"], price=price):
                spent += price
                self.stats["buys"] += 1
                self.stats["spent"] += price
            elif action == "sell" and self.runner.run(w["sell_steps"], price=price):
                self.stats["sells"] += 1

    def run_forever(self) -> None:
        sleep = self.cfg.get("loop_sleep_sec", 5)
        while not self.stopped():
            if not self.paused():
                self.tick_market()   # 시세 매매 우선
                self.tick_shop()
            time.sleep(sleep)
        log.info("종료. 통계=%s", self.stats)


def decide(price: int | None, buy_below: int, sell_above: int, spent: int = 0, budget: int = 0) -> str:
    """시세 판독 실패(None)나 예산 초과는 항상 hold — 오판독으로 인한 오매매 방지."""
    if price is None or price <= 0:
        return "hold"
    if price <= buy_below:
        return "buy" if budget <= 0 or spent + price <= budget else "hold"
    if price >= sell_above:
        return "sell"
    return "hold"
