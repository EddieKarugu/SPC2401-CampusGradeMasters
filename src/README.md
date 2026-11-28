# Source ownership layout

Java sources live in `contributions/<member>/src/` so each handoff folder contains the code that member owns and can commit as a coherent branch/PR. The build script compiles every Java source under `contributions/` together with the shared tests under `tests/`. This intentionally preserves the assignment's `/src` top-level area while avoiding duplicate copies of source files.
