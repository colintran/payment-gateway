#!/usr/bin/env python3
"""
E2E smoke test for the Payment Gateway.
Uses stdlib only — no pip install required.

Exit codes:
  0 — all assertions passed
  1 — assertion failed or unexpected error
"""

import json
import sys
import urllib.request
import urllib.error
import os

BASE_URL = os.environ.get("GATEWAY_URL", "http://localhost:8090")

# ── helpers ───────────────────────────────────────────────────────────────────

def post(path, body):
    data = json.dumps(body).encode()
    req = urllib.request.Request(
        f"{BASE_URL}{path}",
        data=data,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req) as resp:
        return resp.status, json.loads(resp.read())

def get(path):
    req = urllib.request.Request(f"{BASE_URL}{path}", method="GET")
    with urllib.request.urlopen(req) as resp:
        return resp.status, json.loads(resp.read())

def assert_eq(label, actual, expected):
    if actual != expected:
        print(f"  FAIL [{label}]: expected={expected!r}  actual={actual!r}")
        sys.exit(1)
    print(f"  OK   [{label}]: {actual!r}")

def assert_not_none(label, actual):
    if actual is None or actual == "":
        print(f"  FAIL [{label}]: value is empty/null")
        sys.exit(1)
    print(f"  OK   [{label}]: {actual!r}")


# ── test cases ────────────────────────────────────────────────────────────────

def test_authorized_payment():
    print("\n[TEST] POST /api/v1/payment — authorized (card ending in odd digit)")
    status, body = post("/api/v1/payment", {
        "card_number": "2222405343248877",   # ends in 7 → authorized by simulator
        "expiry_month": 4,
        "expiry_year": 2027,
        "currency": "GBP",
        "amount": 100,
        "cvv": "123",
    })
    assert_eq("HTTP status",          status,              201)
    assert_eq("payment status",       body["status"],      "Authorized")
    assert_eq("cardNumberLastFour",   body["cardNumberLastFour"], "8877")
    assert_eq("currency",             body["currency"],    "GBP")
    assert_eq("amount",               body["amount"],      100)
    assert_not_none("id",             body.get("id"))

    card_info = {"cardNumberLastFour": body["cardNumberLastFour"], "status": body["status"], "currency": body["currency"], "amount": body["amount"]}
    return body["id"], card_info


def test_get_payment(payment_id, card_info):
    print(f"\n[TEST] GET /api/v1/payment/{payment_id}")
    status, body = get(f"/api/v1/payment/{payment_id}")
    assert_eq("HTTP status",          status,              200)
    assert_eq("payment status",       body["status"],      card_info["status"])
    assert_eq("cardNumberLastFour",   body["cardNumberLastFour"], card_info["cardNumberLastFour"])
    assert_eq("currency",             body["currency"],    card_info["currency"])
    assert_eq("amount",               body["amount"],      card_info["amount"])


def test_declined_payment():
    print("\n[TEST] POST /api/v1/payment — declined (card ending in even digit)")
    status, body = post("/api/v1/payment", {
        "card_number": "2222405343248878",   # ends in 8 → declined by simulator
        "expiry_month": 4,
        "expiry_year": 2027,
        "currency": "GBP",
        "amount": 50,
        "cvv": "456",
    })
    assert_eq("HTTP status",    status,          201)
    assert_eq("payment status", body["status"],  "Declined")
    
    card_info = {"cardNumberLastFour": body["cardNumberLastFour"], "status": body["status"], "currency": body["currency"], "amount": body["amount"]}
    return body["id"], card_info


def test_invalid_card_number():
    print("\n[TEST] POST /api/v1/payment — 400 on card number too short")
    try:
        post("/api/v1/payment", {
            "card_number": "1234",   # too short, fails @Pattern validation
            "expiry_month": 4,
            "expiry_year": 2027,
            "currency": "GBP",
            "amount": 100,
            "cvv": "123",
        })
        print("  FAIL [HTTP status]: expected 400 but request succeeded")
        sys.exit(1)
    except urllib.error.HTTPError as e:
        assert_eq("HTTP status", e.code, 400)


def test_get_not_found():
    print("\n[TEST] GET /api/v1/payment/00000000-0000-0000-0000-000000000000 — 404")
    try:
        get("/api/v1/payment/00000000-0000-0000-0000-000000000000")
        print("  FAIL [HTTP status]: expected 404 but request succeeded")
        sys.exit(1)
    except urllib.error.HTTPError as e:
        assert_eq("HTTP status", e.code, 404)


# ── main ──────────────────────────────────────────────────────────────────────

if __name__ == "__main__":
    print(f"Running e2e tests against {BASE_URL}")
    test_get_not_found()
    
    payment_id, card_info = test_authorized_payment()
    test_get_payment(payment_id, card_info)
    
    payment_id, card_info = test_declined_payment()
    test_get_payment(payment_id, card_info)
    
    test_invalid_card_number()
    print("\n✅ All e2e tests passed.")
