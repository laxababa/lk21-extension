# Source analysis (2026-12-29)
Direct access was blocked (network allowlist; page fetch failed), so evidence is **search-engine
text extracts only**. No raw HTML was seen: every selector is an assumption.

Observed: `/latest/page/N`, `/populer/page/N`, `/genre/action/page/N`, `/genre/horror/page/N`,
`/latest-series/page/N`; film URLs `/<title>-<year>[-n]`; "Halaman N dari M total halaman";
movie cards "rating year HD hh:mm"; series cards "EPSn S.n"; detail labels Sutradara,
Bintang Film, Negara, Votes, Release, Updated; JSON-LD genre; adult tag `vivamax`.

Not verified: country/year/rating/comment routes, `/sort/...` combined route, search.
The old `gudangvape.com/search.php` endpoint was not contacted or used (third party, unverified).

Classification: adult > series (EPS, S.n, "Season N", span.episode, nontondrama/series link)
> movie (needs runtime or quality) > ambiguous (excluded). Adult filtering relies on tags, so an
untagged adult title can slip through.
