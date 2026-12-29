# Networking
- Host `network.client` (timeouts, cache, cookies per domain).
- HTML requests are tagged: only `tvN.lk21official.cc` over any redirect hop, 1 request/second.
- 429 is surfaced with Retry-After and not retried. No CAPTCHA or rate-limit bypass.
- Search calls the https API declared by `/search` (possibly third party) with query, User-Agent and
  Referer only: no cookies, no redirects. No Referer is added elsewhere. Posters may load from any http(s) host, without the page restriction.
