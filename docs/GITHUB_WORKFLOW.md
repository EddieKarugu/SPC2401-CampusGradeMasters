# GitHub setup checklist

Karugu Edwin Gichuki (Edwin) is the repository coordinator and owner. The local project is prepared for the group workflow, but no remote repository, GitHub invitations, pull requests, or member-authored commits have been created.

1. Use the corrected group name and admission numbers in `TEAM.md`.
2. Edwin creates an empty GitHub repository named `SPC2401-CampusGradeCrew` (if available), invites Ian Mubiri, Fred Ng'ang'a, John Kibuya, Evanson Kinga, and `ewairi`, and confirms they accept. Edwin owns the repository and does not invite himself.
3. Clone the empty repository, copy the shared project scaffold, create the `/src`, `/tests`, `/docs`, `/evidence`, `/scripts`, and five `contributions/<member>/` folders with `.gitkeep` placeholders, and push that one scaffold commit to `main`.
4. Do not seed member-owned implementation files as the coordinator. Send each person their assigned handoff subfolder and any supplemental files listed in `docs/github-member-commit-guide.html`.
5. Each member creates the branch listed in their `contributions/<member>/TASK.md`, commits their owned files on that branch, pushes it, and opens a pull request.
6. The listed reviewer reviews the PR; request changes or approve with a meaningful comment before merge. No member pushes feature work directly to `main`.
7. Confirm every member has commits and has reviewed at least one PR.
8. After report/evidence and all reviews are complete, create and push tag `v1.0`.
9. Put the GitHub URL in `TEAM.md` and include it in the final submission.

Suggested initial setup, after creating the empty remote and copying the shared scaffold (do not copy the member-owned source folders):

```sh
git remote add origin <repository-url>
git add .gitignore README.md TEAM.md build.sh test.sh package.sh run-performance.sh src tests docs evidence scripts contributions
git commit -m "Add assignment repository scaffold and team workflow"
git push -u origin main
```

Suggested member workflow:

```sh
git switch -c feature/<member-task>
git add contributions/<member-folder>
git commit -m "Describe the completed task"
git push -u origin feature/<member-task>
```

Do not claim a PR, review, remote collaborator, or tag until it exists on GitHub.
