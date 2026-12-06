# What the old app stores, and what the new app must read

The native app installs over the React Native build (`com.movieapp.tv`, versionCode 1,
1.0.2) and must open with every profile, watch-progress record, source choice and
subtitle style the viewer had. This file is the contract for that migration, read from
the old source tree (`movie-app/src/lib/storage.ts`, `src/data/stores/`,
`src/state/`).

## Where

- react-native-mmkv v4 (Nitro) roots MMKV at `context.filesDir + "/mmkv"`
  (`HybridMMKVPlatformContext.kt`), so files live in
  `/data/data/com.movieapp.tv/files/mmkv/`.
- Default instance (`createMMKV()`, id `mmkv.default`, no encryption): all user data.
- Instance `persist-query`: React Query's persisted cache. Cache only; the new app
  may ignore or delete it.

Tencent MMKV for Android reads the same file format, so the new app can open the
default instance in place. Verify on a device by copying a real `mmkv/` directory
from the old install before relying on it.

## Keys in the default instance

| Key | Written by | Value |
| --- | ---------- | ----- |
| `@movie_app/profiles` | `LocalProfileStore` | JSON `Profile[]`: `{id, name, avatarUrl}`. Seeded from `mockProfiles` on first launch. |
| `@movie_app/active_profile_id` | `LocalProfileStore` | plain string profile id |
| `@movie_app/active_profile` | Zustand persist (`state/profileStore.ts`) | JSON `{"state":{"activeProfileId":string|null},"version":0}` |
| `@movie_app/progress/{profileId}` | `LocalProgressStore` | JSON `WatchProgress[]` |
| `@movie_app/preferred_source` | Zustand persist (`state/sourceStore.ts`) | JSON `{"state":{"preferredSourceId":"kkphim"|"vsmov"|"nguonc"},"version":0}`, default `vsmov` |
| `@movie_app/subtitle_style` | Zustand persist (`state/subtitleStyleStore.ts`) | JSON `{"state":{"fontId","colorId","sizeId","positionId"},"version":0}`; defaults `default`, `white`, `medium`, `medium`. An unknown id falls back to the default. |

Two keys hold an active profile id. The new app has to decide which one wins when
they disagree; read `BootstrapProvider` in `src/providers/AppProviders.tsx` before
choosing.

## WatchProgress

```
profileId: string
movieId: string
movieSlug: string
episodeSlug: string
serverName: string
sourceId?: "kkphim" | "vsmov" | "nguonc"   // absent on records saved before ADR 0012
positionSeconds: number
durationSeconds: number                    // 0 when not yet known
updatedAt: number                          // Unix ms
```

A record without `sourceId` resolves through the preferred source (ADR 0012). The
migration keeps it that way; it never guesses a source.

## Acceptance

- A test seeds an MMKV directory with every key above, including a record without
  `sourceId`, an unknown subtitle id and disagreeing active-profile keys, and asserts
  the new app reads all of it.
- On the TV: install 1.0.2, watch two titles part-way on two profiles, change source
  and subtitle style, install the new build over it, and confirm each value on screen.
