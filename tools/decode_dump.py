#!/usr/bin/env python3
"""Decodes a Menzomat JSON dump and shows what the app would show: meals, balance, dates, expiry.

    decode_dump.py menzomat-2026-10-13-2144.json
    cat dump.json | decode_dump.py
    decode_dump.py --today 2026-10-20 --profile ns dump.json

A port of StudentCenterProfile (shared/src/commonMain/.../card/data/profile/studentcenter/), in English.
When the profile changes, change this too. The holder's national id is never decoded, as in the app.
"""
from __future__ import annotations  # `int | None` below, on Python 3.9 and older

import argparse
import json
import sys
from dataclasses import dataclass
from datetime import date, datetime, timedelta, timezone

try:
    from zoneinfo import ZoneInfo

    CARD_ZONE = ZoneInfo("Europe/Belgrade")
except Exception:  # no tz database (some Windows installs): fixed offset, good enough for a date
    CARD_ZONE = timezone(timedelta(hours=1))

APPLICATION_IDS = (0x00000D, 0x0D0000)

# File ids.
HOLDER, CARD_NUMBER, BALANCE, COUNTER, LAST_TRANSACTION, DATES, STUDY, CASH, MEDICAL_CHECK = 0, 1, 2, 3, 4, 6, 7, 8, 9
EXPECTED_SIZES = {0x00: 256, 0x01: 15, 0x02: 11, 0x04: 6, 0x05: 6, 0x06: 24, 0x07: 22, 0x08: 6, 0x09: 128, 0x0A: 7}
FIRST_POSTGRADUATE_YEAR = 10
BASE_SCORE, PER_FILE_SCORE = 45, 5
EXPIRES_SOON_DAYS = 30
CARD_YEARS = 2  # a card is replaced this many years after its issue year

MONTHS = ["January", "February", "March", "April", "May", "June",
          "July", "August", "September", "October", "November", "December"]


@dataclass
class Center:
    city_code: int
    profile_id: str
    name: str
    faculties: dict  # faculty id -> English name
    carries_meals_over: bool  # meals left at the end of a month still count through the next one
    next_month_on_sale_from: int | None  # day of the month; None where the card never holds next month
    writes_card_expiry: bool  # file 0x01 holds the card's own expiry, so the yearly renewal is a year earlier


# Sorted by name, like ProfileRegistry: a tie in score goes to the first.
CENTERS = [
    Center(0x01, "bg", "Beograd", {
        1: "Faculty of Architecture",
        3: "Faculty of Civil Engineering",
        5: "Faculty of Economics and Business",
        6: "School of Electrical Engineering",
        7: "Faculty of Mechanical Engineering",
        8: "Faculty of Medicine",
        9: "Faculty of Agriculture",
        12: "Faculty of Transport and Traffic Engineering",
        13: "School of Dental Medicine",
        14: "Faculty of Technology and Metallurgy",
        16: "Faculty of Security Studies",
        17: "Faculty of Organizational Sciences",
        19: "Faculty of Pharmacy",
        22: "Faculty of Music",
        23: "Faculty of Forestry",
        27: "Faculty of Education",
        29: "Faculty of Physics",
        32: "Faculty of Mathematics",
        42: "School of Electrical and Computer Engineering of Applied Studies",
        58: "Faculty of Biology",
    }, carries_meals_over=False, next_month_on_sale_from=27,
       writes_card_expiry=False),
    Center(0x02, "ns", "Novi Sad", {
        1: "Faculty of Technical Sciences",
        2: "Faculty of Philosophy",
        3: "Faculty of Medicine",
        4: "Faculty of Sciences",
        5: "Faculty of Law",
        6: "Faculty of Agriculture",
        8: "Faculty of Technology",
        9: "Academy of Arts",
        15: "Faculty of Economics",
        21: "Higher Education Technical School of Professional Studies",
        24: "Faculty of Sport and Physical Education",
    }, carries_meals_over=True, next_month_on_sale_from=None,
       writes_card_expiry=True),
]


class DecodeError(Exception):
    """A file ended before its field did."""


class Cursor:
    def __init__(self, data):
        self.data, self.pos = data, 0

    @property
    def remaining(self):
        return len(self.data) - self.pos

    def bytes(self, count):
        if self.remaining < count:
            raise DecodeError(f"expected {count} bytes at offset {self.pos}, {self.remaining} left")
        chunk = self.data[self.pos:self.pos + count]
        self.pos += count
        return chunk

    def u8(self):
        return self.bytes(1)[0]

    def skip(self, count):
        self.bytes(count)

    def text(self):
        """One length byte, then that many bytes: UTF-8, or Windows-1250 from older terminals."""
        raw = self.bytes(self.u8())
        try:
            return raw.decode("utf-8")
        except UnicodeDecodeError:
            return raw.decode("cp1250", errors="replace")


def make_date(day, month, year, zero_based=False):
    try:
        return date(2000 + year, month + (1 if zero_based else 0), day)
    except ValueError:
        return None


def is_unset(day, month, year):
    """A date that was never written: all zero, or the first of January 2000 with its month zero or one based."""
    return year == 0 and day <= 1 and month <= 1


def read_date(cursor):
    """DD MM YY, one-based month; None when it is not set."""
    day, month, year = cursor.u8(), cursor.u8(), cursor.u8()
    if is_unset(day, month, year):
        return None
    return make_date(day, month, year)


def read_meals(cursor):
    return {"breakfast": cursor.u8(), "lunch": cursor.u8(), "dinner": cursor.u8()}


def resolve_transaction_date(day, month, year, balance_month, today):
    """Old terminals wrote the month zero based, new ones one based; the balance record (always one based) settles it."""
    one, zero = make_date(day, month, year), make_date(day, month, year, zero_based=True)
    prefer_zero = balance_month is not None and month == balance_month - 1
    ordered = [zero, one] if prefer_zero else [one, zero]
    return next((d for d in ordered if d and d <= today), next((d for d in ordered if d), None))


def in_year(d, year):
    """Like kotlinx-datetime's plus(DatePeriod(years = …)): 29 February becomes 28 February."""
    try:
        return d.replace(year=year)
    except ValueError:
        return d.replace(year=year, day=28)


def find_application(dump):
    for aid in APPLICATION_IDS:
        for app in dump["apps"]:
            if app["aid"] == aid:
                return {f["id"]: f for f in app.get("files", [])}
    return None


def file_data(files, file_id):
    hex_data = (files.get(file_id) or {}).get("dataHex")
    return None if hex_data is None else bytes.fromhex(hex_data)


def city_code(files):
    data = file_data(files, CARD_NUMBER)
    return data[0] if data else None


def byte_size(files, file_id):
    """The size the card reported, else the length of what was read."""
    file = files.get(file_id) or {}
    if file.get("size") is not None:
        return file["size"]
    data = file_data(files, file_id)
    return None if data is None else len(data)


def score(files, center):
    sized = sum(1 for file_id, size in EXPECTED_SIZES.items() if byte_size(files, file_id) == size)
    counter = 1 if (files.get(COUNTER) or {}).get("type") == "Value" else 0
    layout = BASE_SCORE + (sized + counter) * PER_FILE_SCORE
    return layout if city_code(files) == center.city_code else layout // 2


def decode(files, center, read_on):
    """Returns a dict shaped like StudentCard. Never raises; trouble goes into `warnings`."""
    warnings = []

    def read(file_id, block):
        label = f"0x{file_id:02X}"
        file = files.get(file_id)
        data = file_data(files, file_id)
        if data is None:
            error = (file or {}).get("error")
            warnings.append((label, f"could not be read: {error}" if error else "file not found"))
            return None
        try:
            return block(Cursor(data), label)
        except DecodeError:
            warnings.append((label, "data too short"))
            return None

    def holder(c, _):
        return c.text(), c.text()

    def card_file(c, label):
        city = c.u8()
        c.skip(1)
        day, month, year = c.u8(), c.u8(), c.u8()
        card_date = None if is_unset(day, month, year) else make_date(day, month, year, zero_based=True)
        if card_date is None and not is_unset(day, month, year):
            warnings.append((label, f"invalid value: {day}.{month}.{year}"))
        city_again = c.u8()
        if city_again != city:
            warnings.append((label, f"invalid value: {city:02X} {city_again:02X}"))
        number = "".join(chr(b) for b in iter_until_zero(c.bytes(c.remaining)))
        return card_date, number

    def balances(c, label):
        year, month = c.u8(), c.u8()
        # A new card may hold January 2000 until its first use, and then its meals left to buy are not set either.
        unset = (year, month) == (0, 1)
        year_month = (2000 + year, month) if 1 <= month <= 12 and not unset else None
        if year_month is None and not unset:
            warnings.append((label, f"invalid value: {month}/{year}"))
        return {"month": month, "year_month": year_month, "unset": unset,
                "now": read_meals(c), "left_to_buy": c.skip(3) if unset else read_meals(c), "next_month": read_meals(c)}

    bal = read(BALANCE, balances)

    def transaction(c, label):
        day, month, year = c.u8(), c.u8(), c.u8()
        meals = read_meals(c)
        if is_unset(day, month, year):
            return None
        when = resolve_transaction_date(day, month, year, bal["month"] if bal else None, read_on)
        if when is None:
            warnings.append((label, f"invalid value: {day}.{month}.{year}"))
        return when, meals

    def dates(c, _):
        issued = read_date(c)
        c.skip(4)
        return issued, read_date(c)

    def study(c, _):
        return c.u8(), c.u8(), c.text()

    def medical(c, _):
        when = read_date(c)
        return when if c.u8() == 1 else None

    name = read(HOLDER, holder)
    card = read(CARD_NUMBER, card_file)
    last = read(LAST_TRANSACTION, transaction)
    validity_file = read(DATES, dates)
    student = read(STUDY, study)
    cash = read(CASH, lambda c, _: int.from_bytes(c.bytes(3), "big"))
    medical_check = read(MEDICAL_CHECK, medical)

    validated_until = validity_file[1] if validity_file else None
    validity = None
    if validity_file or card:
        card_date = card[0] if card else None
        issued_on = validity_file[0] if validity_file else None
        renewal_due = in_year(card_date, card_date.year - 1) if card_date and center.writes_card_expiry else card_date
        # Where renewals are never written they are assumed until the card is replaced.
        renewed_until = (in_year(card_date, issued_on.year + CARD_YEARS)
                         if card_date and issued_on and not validated_until and not center.writes_card_expiry
                         else None)
        validity = {"issued_on": issued_on,
                    # The later date, so a card that was renewed is never taken for one that was not.
                    "valid_until": max((d for d in (renewal_due, validated_until) if d), default=None),
                    "renewed_until": renewed_until}

    extras = []
    if medical_check:
        extras.append(("Last medical check-up", fmt_date(medical_check)))
    counter = file_data(files, COUNTER)
    if counter is not None and len(counter) >= 4:
        extras.append(("Menza XP", str(int.from_bytes(counter[:4], "little"))))

    # File 0x07 holds the year from before the yearly renewal; the validated-until date only exists once renewed.
    stored_year = student[1] + (1 if validated_until else 0) if student else None
    is_postgraduate = stored_year is not None and stored_year >= FIRST_POSTGRADUATE_YEAR

    return {
        "holder": name, "card_number": (card[1] or None) if card else None,
        "faculty_id": student[0] if student else None,
        "study_year": stored_year - FIRST_POSTGRADUATE_YEAR + 1 if is_postgraduate else stored_year, "is_postgraduate": is_postgraduate,
        "student_id": (student[2] or None) if student else None,
        "validity": validity, "balances": bal, "cash": cash, "last_transaction": last,
        "extras": extras, "warnings": warnings,
    }


def iter_until_zero(data):
    for b in data:
        if b == 0:
            return
        yield b


def fmt_date(d):
    return f"{d.day} {MONTHS[d.month - 1][:3]} {d.year}"


def expiry_message(validity, today):
    on = validity["valid_until"] if validity else None
    if on is None:
        return None
    left = (on - today).days
    if left < 0:
        return "Card expired yesterday" if left == -1 else f"Card expired {-left} days ago"
    if left == 0:
        return "Card expires today"
    if left <= EXPIRES_SOON_DAYS:
        return f"Card expires in {left} day{'s' if left != 1 else ''}"
    return None


def meals_today(bal, carries_over, today):
    """Like mealsToday: ("current" | "carried" | "bought" | "expired", the month they count for, the meals)."""
    ym, now = bal["year_month"], bal["now"]
    this = (today.year, today.month)
    if ym is None:
        return "current", this if bal["unset"] else None, now
    if this <= ym:
        return "current", ym, now
    following = (ym[0] + ym[1] // 12, ym[1] % 12 + 1)
    ahead = bal["next_month"]
    if this != following:
        return "expired", ym, now
    if carries_over:
        return "carried", following, {k: now[k] + ahead[k] for k in now}
    if any(ahead.values()):
        return "bought", following, ahead
    return "expired", ym, now


def valid_as_of(validity, today):
    """Port of Validity.asOf: each time the date passes the card counts as renewed, until it is replaced."""
    if not validity or not validity["valid_until"] or not validity["renewed_until"]:
        return validity
    until = written = validity["valid_until"]
    while today > until and in_year(written, until.year + 1) <= validity["renewed_until"]:
        until = in_year(written, until.year + 1)
    return {**validity, "valid_until": until}


def format_card(card, center, today):
    out = []
    validity = valid_as_of(card["validity"], today)
    if message := expiry_message(validity, today):
        out += [f"!! {message}", ""]

    if card["holder"]:
        out.append(" ".join(part for part in card["holder"] if part) or "Unknown cardholder")
    else:
        out.append("Unknown cardholder")
    if card["faculty_id"] is not None:
        out.append(center.faculties.get(card["faculty_id"], f"Faculty {card['faculty_id']}"))
    studies = [f"{'Master' + chr(39) + 's/doctoral year' if card['is_postgraduate'] else 'Year'} {card['study_year']}"
               if card["study_year"] is not None else None, card["student_id"]]
    if line := " · ".join(s for s in studies if s):
        out.append(line)

    # As the app's hero: the month with the cash beside it, then the meals.
    cash = f"{card['cash']} RSD" if card["cash"] is not None else None
    if bal := card["balances"]:
        state, ym, meals = meals_today(bal, center.carries_meals_over, today)
        title = f"Meals · {MONTHS[ym[1] - 1]} {ym[0]}" if ym else "Meals"
        out += ["", f"{title:<40}{cash}" if cash else title]
        if state == "carried" and any(meals.values()):
            out.append("  Meals carried over from last month")
        elif state == "expired" and any(meals.values()):
            out.append("  !! These meals have expired")
        rows = [("Balance", meals)]
        if state == "current":
            if bal["left_to_buy"]:
                rows.append(("Left to buy", bal["left_to_buy"]))
            on_sale = center.next_month_on_sale_from is not None and today.day >= center.next_month_on_sale_from
            if any(bal["next_month"].values()) or on_sale:
                rows.append(("Next month", bal["next_month"]))
        out.append(f"  {'':<12}{'Breakfast':>10}{'Lunch':>8}{'Dinner':>8}")
        out += [f"  {label:<12}{m['breakfast']:>10}{m['lunch']:>8}{m['dinner']:>8}" for label, m in rows]

    elif cash:
        out += ["", f"Cash balance            {cash}"]

    # As the app's account card: Menza XP above the last transaction, and not again with the extras.
    account = [(label, value) for label, value in card["extras"] if label == "Menza XP"]
    extras = [(label, value) for label, value in card["extras"] if label != "Menza XP"]
    if card["last_transaction"]:
        when, meals = card["last_transaction"]
        eaten = " · ".join(f"{name} ×{meals[key]}" for name, key in
                           (("Breakfast", "breakfast"), ("Lunch", "lunch"), ("Dinner", "dinner")) if meals[key] > 0)
        eaten = eaten or "Purchase / top-up"
        if when:
            account += [("Last transaction", fmt_date(when)), ("", eaten)]
        else:
            account.append(("Last transaction", eaten))
    details = []
    if card["card_number"]:
        details.append(("Card number", card["card_number"]))
    if validity and validity["issued_on"]:
        details.append(("Issued", fmt_date(validity["issued_on"])))
    if validity and validity["valid_until"]:
        details.append(("Card valid until", fmt_date(validity["valid_until"])))

    for rows in (account, details, extras):
        if rows:
            out.append("")
            out += [f"{label:<24}{value}" for label, value in rows]

    if card["warnings"]:
        out += ["", "Some fields could not be read"]
        out += [f"  {field}: {reason}" for field, reason in card["warnings"]]
    return "\n".join(out)


def format_dump(dump, today, forced_profile):
    files = find_application(dump)
    if files is None:
        found = ", ".join(f"0x{app['aid']:06X}" for app in dump["apps"]) or "none"
        return f"Card not recognized: no student center application (0x00000D or 0x0D0000). Applications: {found}", False
    scores = {c.profile_id: score(files, c) for c in CENTERS}
    center = next((c for c in CENTERS if c.profile_id == forced_profile), None)
    if center is None:
        center = max(CENTERS, key=lambda c: scores[c.profile_id])  # a tie goes to the first
        profile = f"{center.name} (automatic, score {scores[center.profile_id]})"
    else:
        profile = f"{center.name} (forced, score {scores[center.profile_id]})"
    read_at = datetime.fromtimestamp(dump["readAtEpochMillis"] / 1000, CARD_ZONE)
    header = f"Profile   {profile}\nRead      {fmt_date(read_at.date())} {read_at:%H:%M} · uid {dump['uid']}"
    return header + "\n\n" + format_card(decode(files, center, read_at.date()), center, today), True


def main():
    parser = argparse.ArgumentParser(description="Show what the Menzomat app would show for a JSON dump.")
    parser.add_argument("dumps", nargs="*", default=["-"], metavar="DUMP", help="dump files; - or none reads stdin")
    parser.add_argument("--today", type=date.fromisoformat, default=datetime.now(CARD_ZONE).date(),
                        metavar="YYYY-MM-DD", help="the day to judge expiry and meals by (default: today)")
    parser.add_argument("--profile", choices=[c.profile_id for c in CENTERS],
                        help="force a city instead of the one written on the card")
    args = parser.parse_args()

    status = 0
    for name in args.dumps:
        try:
            raw = sys.stdin.buffer.read() if name == "-" else open(name, "rb").read()
            text, recognized = format_dump(json.loads(raw), args.today, args.profile)
        except (OSError, ValueError, KeyError, TypeError, AttributeError) as e:
            print(f"{name}: cannot read this dump ({type(e).__name__}: {e})", file=sys.stderr)
            status = 1
            continue
        if len(args.dumps) > 1:
            print(f"== {name}")
        print(text + "\n")
        status = status or (0 if recognized else 1)
    return status


if __name__ == "__main__":
    sys.exit(main())
