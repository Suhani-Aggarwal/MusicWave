# MusicWave — standing rules for coding agents

You are working on **MusicWave**, a Java 21+ music-library project (college final evaluation).
The full plan is in `docs/BLUEPRINT.md`. Read it before starting, and re-read the section
for your current phase whenever you are unsure. The visual reference stylesheet is
`docs/reference/glass.css`.

## Non-negotiable rules
1. **Phases are sequential.** Do exactly the phase the user names, then stop and report. Commit after each phase.
2. **The terminal app must keep working.** `ui.MusicWaveApp` stays runnable and feature-complete.
3. **Keep package names** `model`, `service`, `ui`. GUI code goes in `ui.fx.*`.
4. **No `System.out` in `model` or `service`.** They return data/results; only the CLI prints.
5. **No `javafx.*` imports in `model` or `service`.** The GUI wraps services; services stay pure Java.
6. **No FXML, no `module-info.java`.** Pure Java + one CSS file.
7. **JavaFX UI changes only on the FX Application Thread.**
8. **No network access at runtime.** Bundle fonts/icons; do not hot-link anything.
9. **Readable, student-level code.** Short methods, a comment explaining *why* on non-obvious logic. The author must be able to explain every file in a viva.
10. **Do not guess library versions.** Look up the latest stable on Maven Central.
11. **Verify, don't assume.** After each phase run `mvn -q test` and `mvn -q compile`; for UI phases run the app and read the console for `CSS Error` / `Could not resolve` warnings.
12. If something in the blueprint is impossible or wrong, **say so and propose an alternative** instead of silently deviating.

## Commands
- Build/test: `mvn -q test`
- Run GUI: `mvn javafx:run`
- Run CLI: `mvn -q compile exec:java -Dexec.mainClass=ui.MusicWaveApp`
