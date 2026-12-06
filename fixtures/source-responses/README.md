# Source response fixtures

Real responses from the three live sources, recorded with `curl` on 2026-12-05. Adapter
contract tests load these files. They are never written by the client under test.

| Source | Base URL | Files |
| ------ | -------- | ----- |
| KKPhim | `https://phimapi.com/v1/api` | home, list (`danh-sach/phim-le`), list-series (`danh-sach/phim-bo`), genres, genreMovies (`the-loai/hanh-dong`), countries, countryMovies (`quoc-gia/han-quoc`), search (`tim-kiem?keyword=tay du`), detail-movie (`phim/my-crazy-feminist-girlfriend`), detail-series (`phim/hoang-hau-tai-hon`) |
| VSMov | `https://vsmov.com/api` | list, genres, genreMovies, countries, countryMovies, search, detail-movie (`phim/thu-co-mai`), embed-page.html (the embed page that lists soft subtitles) |
| NguonC | `https://phim.nguonc.com/api` | list, genreMovies, countryMovies, search (`films/...`), detail-movie (`film/la-yeu`) |

VSMov has no `home` endpoint and NguonC has no `the-loai`, `quoc-gia` or `home`
list endpoints, so those files do not exist. Re-record when a source changes shape; a
contract test failing on a fresh recording is the signal.
 