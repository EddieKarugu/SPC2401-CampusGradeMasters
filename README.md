# KYUCampusGrade

Java RMI grading service for the SPC 2401 Distributed Operating Systems group assignment.

## Requirements

- Java 17 or newer. This project compiles with `javac --release 17` and was verified with the machine's installed OpenJDK 21 runtime.
- Python 3 and Matplotlib are needed only to create the performance graph.
- Linux/macOS shell for the supplied scripts.

## Build and tests

```sh
./build.sh
./test.sh
./run-performance.sh
```

`./test.sh` runs store/service unit tests and a separate-process RMI test with a registry, server, student callback client, and lecturer client. Test logs are saved under `evidence/`. The performance command records local in-process and RMI-loopback latency/throughput for 1, 2, 4, 8, and 16 concurrent workers, then writes a CSV and PNG.

## Run the registry, server, and clients

Set the same registry host and port in each process. Do not put credentials in the environment or repository.

```sh
export KYU_RMI_HOST=127.0.0.1
export KYU_RMI_PORT=1099
```

Terminal 1:

```sh
java -cp build/classes kyu.campusgrade.app.RegistryMain
```

Terminal 2:

```sh
java -cp build/classes kyu.campusgrade.app.ServerMain
```

Terminal 3 (student callback; waits up to 60 seconds):

```sh
java -cp build/classes kyu.campusgrade.student.StudentClient KYU001 SPC2401 3600000 60000
```

Terminal 4 (lecturer; each command is a separate invocation):

```sh
java -cp build/classes kyu.campusgrade.lecturer.LecturerClient submit KYU001 SPC2401 78
java -cp build/classes kyu.campusgrade.lecturer.LecturerClient get KYU001 SPC2401
java -cp build/classes kyu.campusgrade.lecturer.LecturerClient publish SPC2401
```

Configuration:

- `KYU_RMI_HOST` and `KYU_RMI_PORT` are required; neither is hard-coded into the service.
- `KYU_REQUEST_WORKERS` (default 8), `KYU_NOTIFICATION_WORKERS` (default 20), `KYU_CALL_TIMEOUT_MS` (default 3000), `KYU_MAX_ATTEMPTS` (default 3), and `KYU_LOG_FILE` (default `logs/failures.log`) are optional.
- A submit retry must reuse its request ID. The lecturer client accepts a caller-provided ID as its final `submit` argument. Publishing also accepts a request ID so a retry does not enqueue duplicate callbacks.
- Lease duration is supplied in milliseconds and is capped at 30 days.

## Repository layout

- `contributions/<member>/`: source files owned by that member and a handoff task card. Each member works on a feature branch and submits a reviewed pull request.
- `tests/`: executable test sources.
- `docs/`: report source, diagram, test plan, and workflow notes.
- `evidence/`: actual test output, integration logs, performance measurements, and graph.
- `TEAM.md`: group roster, work split, and contribution-statement template.
- `src/README.md`: explains why source ownership is arranged in member folders.
- `report.pdf` and `github-member-commit-guide.pdf` are standalone PDFs in the project root and are deliberately excluded from the ZIP package.
- `docs/github-member-commit-guide.html`: source for the member commit guide. Regenerate the root-level guide PDF with `python3 scripts/build-member-guide.py`.

## Submission checklist

- [ ] Each member completes their assigned task card, commits from their own branch, and reviews a teammate's pull request.
- [ ] Replace the pending GitHub URL in `TEAM.md`, invite `ewairi` as collaborator, and tag the completed GitHub repository `v1.0`.
- [ ] Each member writes and signs their five-line contribution statement in `TEAM.md`.
- [ ] Read the report's stated local-network and failure-injection test limitations before submission.
- [ ] Rebuild and run `./test.sh`, then recreate the ZIP with `./package.sh`.
