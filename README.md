# Black Cat Tail — Fabric 1.21.11

This is a Fabric client-mod source project for a slim, solid-black, volumetric
3D cat tail. It uses five connected cuboid segments, tapering toward the tip,
with idle/walking sway. The tail is rendered relative to the player's torso
so it follows torso rotation and crouching.

## Important
This ZIP is **source code**, not a compiled `.jar`. Minecraft cannot load the
ZIP directly. The project has not been compiled or launched in a Minecraft
client in this environment, so compatibility is not yet verified.

## Easiest build route: GitHub Actions
A workflow is included at `.github/workflows/build.yml`.

1. Create a new empty repository on GitHub.
2. Upload the contents of this ZIP to the repository (extract it first).
3. Open the repository's **Actions** tab.
4. Run **Build Black Cat Tail** (or push to `main` to trigger it).
5. When the workflow succeeds, open the run and download the artifact named
   `black-cat-tail-fabric-1.21.11`.
6. Extract that artifact and put the `.jar` in `.minecraft/mods`.
7. Also install Fabric API for Minecraft 1.21.11.

## Local build
Requires Java 21 and Gradle. Run `gradle build`; the JAR should appear in
`build/libs/`.

## Target
- Minecraft Java 1.21.11
- Fabric Loader 0.18.x
- Java 21
- Fabric API 0.141.x for 1.21.11
