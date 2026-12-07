# Design

- Design in Penpot through its MCP server, not by clicking in the browser. The file is named
  "Unlock Alarm":
  http://localhost:9001/#/workspace?team-id=7a3ba93c-8cf0-801e-8008-e4b5cb4ef848&file-id=981da3f9-c426-8154-8009-0f1f62c6a07b&page-id=981da3f9-c426-8154-8009-0f1f62c6a07c
- Page 1: screens 01–13 (dark, 412×892, Manrope, colors in the file library; 11 is the app icon).
- Style: dark metal 3D owl with cyan accents. The user rejected the flat owls.
- Owl renders: `design/owl/dark-{awake,asleep}.png`, regenerated with Blender by `design/owl/owl_dark.py`
  (it reuses helpers from `owl.py`). App images come from `design/owl/export_android.py`.
- The user's reference wallpaper is someone else's art: do not ship it.
- Launcher icon is the 3D owl; status bar and themed icons are a one-colour silhouette.
