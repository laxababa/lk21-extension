# Networking
- Host `network.client` (timeouts, cache, cookies per domain).
- HTML requests are tagged: only `tvN.lk21official.cc` over any redirect hop, 1 request/second.
- 429 is surfaced with Retry-After and not retried. No CAPTCHA or rate-limit bypass.
- No Referer is added. Posters may load from any http(s) host, without the page restriction.
