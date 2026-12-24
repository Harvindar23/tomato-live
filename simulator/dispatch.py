import argparse
import concurrent.futures
import hashlib
import hmac
import json
import math
import os
import statistics
import time
import urllib.error
import urllib.request
import uuid
from dataclasses import dataclass


@dataclass(frozen=True)
class Assignment:
    order_id: str
    rider: dict
    accepted_at: float


class Api:
    def __init__(self, base, secret):
        self.base = base.rstrip("/")
        self.secret = secret.encode()

    def request(self, path, *, token=None, data=None, method=None, headers=None):
        body = None if data is None else json.dumps(data, separators=(",", ":")).encode()
        return self.send(path, token, body, method, headers)

    def send(self, path, token, body, method, headers):
        headers = dict(headers or {})
        if token:
            headers["Authorization"] = "Bearer " + token
        if body is not None:
            headers["Content-Type"] = "application/json"
        request = urllib.request.Request(self.base + path, data=body, method=method, headers=headers)
        try:
            with urllib.request.urlopen(request, timeout=10) as response:
                content = response.read()
                return json.loads(content) if content else None
        except urllib.error.HTTPError as error:
            content = error.read().decode(errors="replace")
            raise RuntimeError(f"{request.get_method()} {path} returned {error.code}: {content}") from error

    def pay(self, order_id):
        payload = {"id": str(uuid.uuid4()), "type": "payment.succeeded",
                   "data": {"order_id": order_id, "amount": 349}}
        raw = json.dumps(payload, separators=(",", ":")).encode()
        timestamp = str(int(time.time()))
        signature = hmac.new(self.secret, timestamp.encode() + b"." + raw, hashlib.sha256).hexdigest()
        self.send("/api/payments/webhook", None, raw, "POST", {"X-Signature": f"t={timestamp},v1={signature}"})

    def status(self, order_id, actor, status):
        return self.request(f"/api/orders/{order_id}/status", token=actor["token"], data={"status": status})


class Simulation:
    def __init__(self, api, options):
        self.api = api
        self.options = options
        self.lat = options.lat
        self.lng = options.lng
        self.ready_at = {}
        self.assignments = {}
        self.completed = set()
        self.violations = []
        self.latencies = []

    def run(self):
        actors = self.api.request("/api/eval/actors", data={
            "riders": self.options.riders, "restaurants": 1, "customers": min(self.options.orders, 500),
            "rider_capacity": 2, "near": {"lat": self.lat, "lng": self.lng}
        })
        with concurrent.futures.ThreadPoolExecutor(max_workers=self.options.workers) as pool:
            self.drive(pool, actors)
        return self.report()

    def drive(self, pool, actors):
        start = time.monotonic()
        deadline = start + self.options.duration + self.options.drain
        next_ping = start
        submissions = []
        submitted = 0
        while time.monotonic() < deadline and len(self.completed) < self.options.orders:
            now = time.monotonic()
            if now >= next_ping:
                list(pool.map(lambda pair: self.ping(*pair, now - start), enumerate(actors["riders"])))
                next_ping = now + 5

            target = min(self.options.orders, 1 + int((now - start) * self.options.orders / self.options.duration))
            while submitted < target:
                customer = actors["customers"][submitted % len(actors["customers"])]
                submissions.append(pool.submit(self.place_order, customer, actors["restaurants"][0]))
                submitted += 1

            for future in [future for future in submissions if future.done()]:
                order, ready_at = future.result()
                self.ready_at[order] = ready_at
                submissions.remove(future)

            self.finish_deliveries(pool, now)
            if len(self.ready_at) > len(self.assignments):
                self.accept_offers(pool, actors["riders"])
            time.sleep(0.5)

        for future in submissions:
            order, ready_at = future.result()
            self.ready_at[order] = ready_at

    def ping(self, index, rider, elapsed):
        angle = index + elapsed / 15
        point = {"lat": self.lat + 0.009 * math.sin(angle), "lng": self.lng + 0.009 * math.cos(angle)}
        self.api.request(f"/api/riders/{rider['id']}/location", token=rider["token"], data=point)

    def place_order(self, customer, restaurant):
        order = self.api.request("/api/orders", token=customer["token"], headers={"Idempotency-Key": str(uuid.uuid4())},
                                 data={"restaurant_id": restaurant["id"], "total": 349,
                                       "delivery_lat": self.lat + 0.007, "delivery_lng": self.lng + 0.006})
        self.api.pay(order["id"])
        self.api.status(order["id"], restaurant, "ACCEPTED")
        ready_at = time.monotonic()
        self.api.status(order["id"], restaurant, "READY")
        return order["id"], ready_at

    def accept_offers(self, pool, riders):
        known = set(self.ready_at) - self.completed
        results = list(pool.map(lambda rider: self.pick_up(rider, known), riders))
        for result in results:
            for assignment in result:
                self.record_assignment(assignment)

    def pick_up(self, rider, known):
        path = f"/api/riders/{rider['id']}/offers"
        entries = self.api.request(path, token=rider["token"])["offers"]
        assignments = []
        for offer in entries:
            order = offer["order_id"]
            if order in known:
                self.api.request(f"{path}/{offer['offer_id']}/accept", token=rider["token"], method="POST")
                accepted_at = time.monotonic()
                self.api.status(order, rider, "PICKED_UP")
                assignments.append(Assignment(order, rider, accepted_at))
        return assignments

    def record_assignment(self, assignment):
        if assignment.order_id in self.assignments:
            self.violations.append(f"Order assigned twice: {assignment.order_id}")
            return
        self.assignments[assignment.order_id] = assignment
        active = sum(item.rider["id"] == assignment.rider["id"] and item.order_id not in self.completed
                     for item in self.assignments.values())
        if active > assignment.rider["capacity"]:
            self.violations.append(f"Rider over capacity: {assignment.rider['id']}")
        self.latencies.append(assignment.accepted_at - self.ready_at[assignment.order_id])

    def finish_deliveries(self, pool, now):
        due = [item for item in self.assignments.values()
               if item.order_id not in self.completed and now - item.accepted_at >= self.options.delivery_delay]
        list(pool.map(lambda item: self.api.status(item.order_id, item.rider, "DELIVERED"), due))
        self.completed.update(item.order_id for item in due)

    def report(self):
        report = {"requested": self.options.orders, "ready": len(self.ready_at), "assigned": len(self.assignments),
                  "delivered": len(self.completed), "riders": self.options.riders, "violations": self.violations}
        if self.latencies:
            latencies = sorted(self.latencies)
            p95 = latencies[math.ceil(0.95 * len(latencies)) - 1]
            report.update(ready_to_accept_p50_seconds=round(statistics.median(latencies), 3),
                          ready_to_accept_p95_seconds=round(p95, 3))
        return report


def positive(value):
    number = int(value)
    if number <= 0:
        raise argparse.ArgumentTypeError("must be positive")
    return number


def main():
    parser = argparse.ArgumentParser(description="Run synthetic orders and moving riders against Tomato Live.")
    parser.add_argument("--url", default="http://127.0.0.1:8080")
    parser.add_argument("--orders", type=positive, default=200)
    parser.add_argument("--riders", type=positive, choices=range(1, 501), default=100, metavar="1..500")
    parser.add_argument("--duration", type=positive, default=120)
    parser.add_argument("--drain", type=positive, default=45)
    parser.add_argument("--delivery-delay", type=positive, default=3)
    parser.add_argument("--workers", type=positive, default=24)
    parser.add_argument("--lat", type=float, default=28.6139)
    parser.add_argument("--lng", type=float, default=77.2090)
    options = parser.parse_args()
    secret = os.environ.get("TOMATO_PAYMENT_WEBHOOK_SECRET")
    if not secret:
        parser.error("set TOMATO_PAYMENT_WEBHOOK_SECRET to the configured sandbox webhook secret")
    report = Simulation(Api(options.url, secret), options).run()
    print(json.dumps(report, indent=2))
    return 1 if report["violations"] or report["delivered"] != options.orders else 0


if __name__ == "__main__":
    raise SystemExit(main())
