# Gym Pro — Media integration update

This package adds a populated exercise video catalog to the supplied Gym Pro project.

## Included
- 46 curated exercise-to-video mappings for the existing exercise seed slugs.
- Short 3–11 second looping MP4 demonstrations served from the version-pinned jsDelivr URL.
- The existing Media3 player and download manager remain the playback/offline mechanism. Open an exercise, play its demonstration, and use the player download action to keep it offline.
- Video collection source: `namnq/workout-free-videos`, released under CC0 1.0 Universal (public domain). No attribution is required; source is recorded in the catalog for provenance.

## Network/offline behavior
- Internet is required for first playback and download.
- After a video finishes downloading in the app, it can be played offline using the existing downloads/library UI.
- This ZIP does not contain the MP4 binaries; the app fetches them from the pinned CDN URL.

## Important limitation
This update does **not** add a set of verified real-human exercise still photos. The current exercise screen continues to show its muscle-anatomy illustration. I have not substituted AI/cartoon images or claimed unverified image rights. The supplied photo dataset considered during research has unclear image licensing, so those images were not bundled.

## Source
- https://github.com/namnq/workout-free-videos
- Version pinned in app URLs: `v2.0.0`
