# Network floor

Time the network alone takes, with no app in the way. Any metric that waits on these
requests cannot be faster than the sum of the requests on its critical path. A metric
that misses the 5x target is reported as app overhead above this floor.

## How it was measured

`curl` from the development Mac (not the TV), one cold request per row, recorded
2026-12-05. Columns are seconds. Single samples: treat them as order of magnitude, not as
the floor itself. The floor that counts is re-measured from the TV on its own network
(see "Open" below).

## API endpoints

| Source | Endpoint | HTTP | TTFB (s) | Total (s) | Bytes |
| ------ | -------- | ---- | -------- | --------- | ----- |
| nguonc | list | 200 | 0.241 | 0.242 | 6818 |
| nguonc | genreMovies | 200 | 0.144 | 0.144 | 6874 |
| kkphim | home | 200 | 0.881 | 0.902 | 8595 |
| nguonc | countryMovies | 200 | 0.180 | 0.181 | 6834 |
| kkphim | list | 200 | 0.227 | 0.228 | 7682 |
| nguonc | search | 200 | 0.643 | 0.646 | 8992 |
| vsmov | list | 200 | 1.714 | 1.715 | 3189 |
| kkphim | genres | 200 | 0.415 | 0.415 | 1103 |
| vsmov | genres | 200 | 0.422 | 0.424 | 1028 |
| kkphim | genreMovies | 200 | 1.016 | 1.018 | 10509 |
| vsmov | genreMovies | 200 | 2.946 | 2.948 | 3765 |
| vsmov | countries | 200 | 0.413 | 0.417 | 2998 |
| kkphim | countries | 200 | 5.698 | 5.698 | 1371 |
| vsmov | countryMovies | 200 | 3.294 | 3.296 | 3513 |
| kkphim | countryMovies | 200 | 1.537 | 1.545 | 8407 |
| vsmov | search | 200 | 1.409 | 1.409 | 2160 |
| kkphim | search | 200 | 1.340 | 1.343 | 8455 |
| kkphim | detail-movie | 200 | 0.205 | 0.206 | 1617 |
| kkphim | detail-series | 200 | 1.349 | 1.351 | 2198 |
| vsmov | detail-movie | 200 | 0.515 | 0.520 | 939 |
| nguonc | detail-movie | 200 | 0.181 | 0.182 | 1485 |

## Playback path

| Step | Result |
| ---- | ------ |
| kkphim master | 200 ttfb=0.098 total=0.098 99B |
| kkphim variant | 200 ttfb=0.091 total=0.126 40606B |
| kkphim segment0 | 200 ttfb=0.128 total=0.370 512864B |
| vsmov master | 200 ttfb=1.082 total=2.367 3188B |
| vsmov segment0 | 200 ttfb=0.734 total=0.937 438677B |
| vsmov embed | 200 total=1.134 4875B |

KKPhim publishes a master playlist that points at one variant. VSMov's `master.m3u8`
is already a media playlist. VSMov's play path also fetches the embed page to read the
subtitle list, so its TTFF floor includes that request unless it runs in parallel with
the playlist.

## Observations

- VSMov, the default source, is the slowest: list and taxonomy calls take 1.4 to 3.3 s
  to first byte, against 0.2 to 1.5 s for KKPhim and NguonC.
- KKPhim `quoc-gia` took 5.7 s once. One sample, so it may be noise, but it is
  inside the 8 s source timeout and would block a fallback chain for that long.
- Home on VSMov therefore waits seconds on the network. A 5x cold-start target on
  "first row of posters visible" is likely network-bound; the harness reports the
  network share separately.

## Open

- Re-measure every row from the TV. Check whether the TV's shell has `curl` or
  `wget`; if not, time the requests from a small instrumented test in the new app and
  apply the same method to the old app's traffic with a Perfetto network trace.
- Take at least 10 samples per row and report median and range.
