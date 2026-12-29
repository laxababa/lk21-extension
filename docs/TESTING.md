# Testing
`./tools/test.sh` (needs only a Gradle distribution and JDK).

Still to do: live pages, Android build, device test. On device check: source loads (logcat for
NoSuchMethodError, AbstractMethodError, ClassNotFoundException), Popular, Latest, page 2, each
filter, details, posters, pasted URL, empty-episode behaviour.
**Most useful next step:** save the HTML of a listing page, a film page and a search result from a
browser and replace the synthetic fixtures.
