"""Exercise signup and tenant boundaries through the actual HTTPS-capable application stack."""
import base64
import hashlib
import html
import http.cookiejar
import json
import os
import re
import secrets
import sys
import time
from urllib import parse, request
from urllib.error import HTTPError

WEB = "http://localhost:5173"
AUTH = "http://localhost:8083"
API = "http://localhost:8080"
ACCOUNTS = "/api/admin/accounts"
ATTENDANCE = "/attendance/attendance"
PAYROLL = "/payroll/api/payroll"
FIRST = "first@example.invalid"
SECOND = "second@example.invalid"
PASSWORD = os.environ["TEST_SIGNUP_PASSWORD"]


class NoRedirect(request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def send(url, *, method=None, data=None, form=False, token=None, browser=None):
    headers = {"Authorization": "Bearer " + token} if token else {}
    body = None
    if data is not None:
        headers["Content-Type"] = "application/x-www-form-urlencoded" if form else "application/json"
        body = (parse.urlencode(data) if form else json.dumps(data)).encode()
    req = request.Request(url, data=body, headers=headers, method=method)
    try:
        response = (browser or request.build_opener(NoRedirect())).open(req, timeout=8)
    except HTTPError as error:
        response = error
    with response:
        return response.code, response.headers, response.read()


def call(base, path, expected, **kwargs):
    status, _, body = send(base + path, **kwargs)
    method = kwargs.get("method") or ("POST" if kwargs.get("data") is not None else "GET")
    assert status == expected, f"{method} {path}: expected {expected}, got {status}"
    return json.loads(body) if body and status < 300 and body.startswith((b"{", b"[")) else None


def login(email, password):
    browser = request.build_opener(request.HTTPCookieProcessor(http.cookiejar.CookieJar()), NoRedirect())
    verifier = secrets.token_urlsafe(48)
    challenge = base64.urlsafe_b64encode(hashlib.sha256(verifier.encode()).digest()).decode().rstrip("=")
    state = secrets.token_urlsafe(16)
    callback = WEB + "/login/callback"
    authorization = AUTH + "/oauth2/authorize?" + parse.urlencode(dict(
        client_id="peopledesk-web", response_type="code", redirect_uri=callback,
        scope="openid profile", state=state, code_challenge=challenge, code_challenge_method="S256",
    ))
    status, _, _ = send(authorization, browser=browser)
    assert status == 302, f"OIDC authorize: {status}"
    status, _, page = send(AUTH + "/login", browser=browser)
    csrf = re.search(rb'name="_csrf" value="([^"]+)"', page)
    assert status == 200 and csrf, "OIDC login page and CSRF token"
    status, headers, _ = send(AUTH + "/login", browser=browser, form=True,
                              data=dict(username=email, password=password, _csrf=html.unescape(csrf[1].decode())))
    assert status == 302 and "error" not in headers.get("Location", ""), "OIDC credentials rejected"
    status, headers, _ = send(parse.urljoin(AUTH, headers["Location"]), browser=browser)
    query = parse.parse_qs(parse.urlparse(headers.get("Location", "")).query)
    assert status == 302 and query.get("state") == [state] and query.get("code"), "OIDC callback failed"
    return call(AUTH, "/oauth2/token", 200, form=True, data=dict(
        grant_type="authorization_code", client_id="peopledesk-web", code=query["code"][0],
        redirect_uri=callback, code_verifier=verifier,
    ))["access_token"]


def signup(email, password=PASSWORD, **extra):
    return dict(fullName="Synthetic Tester", email=email, password=password, confirmPassword=password, **extra)


def wait_for_routes(token):
    for _ in range(55):
        status, _, _ = send(API + "/attendance/employees", token=token)
        if status == 200:
            return
        time.sleep(2)
    raise AssertionError("Attendance did not register with Eureka")


def main():
    if sys.argv[1] == "persistence":
        first = login(FIRST, PASSWORD)
        assert call(AUTH, "/api/me", 200, token=first)["email"] == FIRST
        wait_for_routes(first)
        employees = call(API, "/attendance/employees", 200, token=first)
        assert any(employee["name"] == "Synthetic updated" for employee in employees), "Demo record did not persist"
        print("Signup and employee data persisted across MySQL and Auth restarts")
        return

    call(AUTH, "/api/signup", 400, data=signup(FIRST, "short"))
    call(AUTH, "/api/signup", 201, data=signup(" FIRST@EXAMPLE.INVALID "))
    call(AUTH, "/api/signup", 409, data=signup(FIRST))
    call(AUTH, "/api/signup", 201, data=signup(SECOND))
    first, second = login(FIRST, PASSWORD), login(SECOND, PASSWORD)
    legacy = login("legacy@example.invalid", os.environ["TEST_LEGACY_PASSWORD"])
    first_account = call(AUTH, ACCOUNTS, 200, token=first)
    second_account = call(AUTH, ACCOUNTS, 200, token=second)
    assert [a["email"] for a in first_account] == [FIRST]
    assert [a["email"] for a in second_account] == [SECOND]
    assert [a["email"] for a in call(AUTH, ACCOUNTS, 200, token=legacy)] == ["legacy@example.invalid"]
    first_id = first_account[0]["id"]
    call(AUTH, f"{ACCOUNTS}/{first_id}", 404, token=second, method="DELETE")
    call(AUTH, f"{ACCOUNTS}/{first_id}/role", 404, token=second, method="PATCH", data=dict(role="ADMIN"))
    call(AUTH, f"{ACCOUNTS}/{first_id}/enabled", 403, token=first, method="PATCH", data=dict(enabled=False))

    wait_for_routes(first)
    assert call(API, "/attendance/employees", 200, token=legacy) == []
    sample = call(API, "/attendance/employees", 200, token=first)
    second_sample = call(API, "/attendance/employees", 200, token=second)
    assert len(sample) == len(second_sample) == 1 and sample[0]["id"] != second_sample[0]["id"]
    details = dict(name="Synthetic Employee", email="employee@example.invalid",
                   department="Demo", designation="Tester", techStack="Java", salary=1000)
    employee = call(API, "/attendance/addEmp", 201, token=first, data=details)
    eid = employee["id"]
    details["name"] = "Synthetic updated"
    call(API, f"/attendance/updateEmp/{eid}", 404, token=second, method="PUT", data=details)
    call(API, f"/attendance/updateEmp/{eid}", 200, token=first, method="PUT", data=details)
    call(API, f"/attendance/deleteEmp/{eid}", 404, token=second, method="DELETE")
    call(API, f"/attendance/findbyid/{eid}", 404, token=second)
    assert eid not in {record["id"] for record in call(API, "/attendance/employees", 200, token=second)}
    call(API, "/attendance/addEmp", 400, token=second, data=dict(details, id=eid, workspaceId="legacy"))

    member = dict(email="member@example.invalid", initialPassword=PASSWORD, role="EMPLOYEE", employeeId=eid)
    call(AUTH, ACCOUNTS, 400, data=member, token=second)
    call(AUTH, ACCOUNTS, 400, data=dict(member, email="employee@example.com"), token=first)
    call(AUTH, ACCOUNTS, 201, data=member, token=first)
    call(AUTH, ACCOUNTS, 201, data=dict(email="hr@example.invalid", initialPassword=PASSWORD, role="HR"), token=first)
    hr = login("hr@example.invalid", PASSWORD)
    employee_token = login(member["email"], PASSWORD)
    call(AUTH, ACCOUNTS, 403, token=hr)
    call(AUTH, ACCOUNTS, 403, token=employee_token)
    assert call(API, "/attendance/employees/me", 200, token=employee_token)["id"] == eid
    call(API, "/attendance/employees", 403, token=employee_token)

    attendance = dict(employeeId=eid, attendanceDate="2026-12-01", status="PRESENT")
    record = call(API, ATTENDANCE, 201, token=hr, data=attendance)
    aid = record["id"]
    call(API, ATTENDANCE, 201, token=first, data=dict(attendance, attendanceDate="2026-12-02"))
    call(API, ATTENDANCE, 404, token=second, data=attendance)
    call(API, f"{ATTENDANCE}/{aid}", 404, token=second)
    call(API, f"{ATTENDANCE}/{aid}", 404, token=second, method="PUT", data=attendance)
    call(API, f"{ATTENDANCE}/{aid}", 404, token=second, method="DELETE")
    call(API, f"{ATTENDANCE}/{aid}", 200, token=first, method="PUT", data=attendance)
    assert len(call(API, f"{ATTENDANCE}/employee/{eid}", 200, token=employee_token)) == 2

    payroll = dict(employeeId=eid, basicSalary=1000, bonus=10, deductions=5, month=12, year=2026)
    for _ in range(55):
        status, _, _ = send(API + PAYROLL + "/attendance-health", token=first)
        if status == 200:
            break
        time.sleep(2)
    else:
        raise AssertionError("Payroll could not resolve Attendance through Eureka")
    call(API, PAYROLL, 404, token=second, data=payroll)
    saved = call(API, PAYROLL, 201, token=hr, data=payroll)
    assert saved["netSalary"] == 1005
    assert call(API, PAYROLL, 200, token=second) == []
    call(API, f"{PAYROLL}/{saved['id']}", 200, token=employee_token)
    call(API, f"{PAYROLL}/{saved['id']}", 404, token=second)
    call(API, f"{PAYROLL}/{saved['id']}", 404, token=second, method="DELETE")
    call(API, f"{PAYROLL}/{saved['id']}", 204, token=first, method="DELETE")
    call(API, f"{ATTENDANCE}/{aid}", 204, token=first, method="DELETE")
    disposable = call(API, "/attendance/addEmp", 201, token=first, data=details)
    call(API, f"/attendance/deleteEmp/{disposable['id']}", 200, token=first, method="DELETE")
    call(API, PAYROLL + "/attendance-based", 400, token=hr, data=payroll)
    for day in range(3, 28):
        call(API, ATTENDANCE, 201, token=hr, data=dict(
            attendance, attendanceDate=f"2026-12-{day:02}", status="ABSENT" if day == 3 else "PRESENT",
        ))
    computed = call(API, PAYROLL + "/attendance-based", 201, token=hr, data=payroll)
    assert computed["netSalary"] == 966.54
    call(API, PAYROLL + "/attendance-based", 404, token=second, data=payroll)
    for _ in range(4):
        call(AUTH, "/api/signup", 409, data=signup(FIRST))
    call(AUTH, "/api/signup", 429, data=signup(FIRST))
    print("Signup, legacy access, role checks and cross-workspace isolation passed")


if __name__ == "__main__":
    main()
