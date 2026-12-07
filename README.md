# Team Invictus 
— Unconquered. — Undefeated. — Unbroken.

Invictus means unconquered, undefeated, and unbroken. It represents our team's determination, resilience, and commitment to overcoming challenges and succeeding together.

# Project RedStack-Bazaar
RedStack Bazaar is a collaborative software development project developed by Team Invictus as part of the CodeLine RedStack training program.

# Contribution Guidelines — Team Invictus

All commands below are for **Windows PowerShell / IntelliJ IDEA Terminal**.

## Initial Setup (One Time Only)

Accept the GitHub collaborator invitation.

Clone the repository:

```powershell
git clone https://github.com/MutasimX/RedStack-Bazaar-Invictus.git
```

Navigate to the project folder:

```powershell
cd RedStack-Bazaar-Invictus
```

Open the project in IntelliJ IDEA and make sure Java 17 is configured.

---

## Contribution Guidelines

### Step 1 — Get Your Ticket

Go to GitHub Issues and copy your assigned ticket ID and title.

### Step 2 — Check Your Current Branch

```powershell
git status
```

Make sure you have no uncommitted changes and switch to the `main` branch.

```powershell
git checkout main
```

### Step 3 — Pull the Latest Changes

Make sure your local project is up to date.

```powershell
git pull origin main
```

### Step 4 — Create a New Branch

Create a new branch from the latest `main` branch.

**Branch naming convention:**

```text
feature/<ticket-id>-<yourname>-<ticket-title>
```

Example:

```powershell
git branch feature/12-mutasim-create-product-api
```

Use lowercase letters and separate words with hyphens.

### Step 5 — Checkout Your New Branch

```powershell
git checkout feature/12-mutasim-create-product-api
```

Verify your current branch:

```powershell
git branch
```

**NOTE:** You can combine Steps 4 and 5 using:

```powershell
git checkout -b feature/12-mutasim-create-product-api
```

### Step 6 — Work on Your Task

Move your ticket to **In Progress** and start working on your assigned task.

### Step 7 — Test Your Changes

Before pushing your changes, run:

```powershell
.\mvnw.cmd clean test
```

Make sure there are no failures or errors and the result shows `BUILD SUCCESS`.

### Step 8 — Commit and Push Your Changes

```powershell
git status
git add .
git commit -m "#12 Implement product API"
```

When pushing a new branch for the first time:

```powershell
git push -u origin feature/12-mutasim-create-product-api
```

For subsequent changes on the same branch:

```powershell
git add .
git commit -m "#12 Update product API"
git push
```

**NOTE:** The upstream command (`-u`) is required only once per new branch.

### Step 9 — Create a Pull Request

Go to GitHub and click **Compare & pull request**.

- Base branch: `main`
- Compare branch: `feature/12-mutasim-create-product-api`
- Title: `#12 - Create Product API`
- Description: Briefly explain your changes.
- Link your ticket by adding `Closes #12` to the description.

Add your reviewers and click **Create pull request**.

### Step 10 — Ready for Review

Move the ticket to **Ready for Review** and share your pull request link in our private Slack channel.

### Step 11 — Wait for Approvals

Wait for at least **3 approvals** from eligible reviewers.

If changes are requested, make the corrections on the same branch, test them, and run:

```powershell
git add .
git commit -m "#12 Address review feedback"
git push
```

The existing pull request will be updated automatically. There is no need to create another pull request.

Request another review if previous approvals are dismissed.

### Step 12 — Squash and Merge

Once you receive at least 3 approvals and all required conditions are satisfied:

- Click **Squash and merge**.
- Confirm the merge.
- Delete the remote feature branch.
- Move the ticket to **Done**.

### Step 13 — Switch Back to Main

```powershell
git checkout main
```

### Step 14 — Pull the Latest Changes

```powershell
git pull origin main
```

### Step 15 — Start a New Task

Repeat the same steps from Step 1 for every new task.

---

## Branch Naming Conventions

```text
<type>/<ticket-id>-<yourname>-<ticket-title>
```

| Type | Example |
|---|---|
| Feature | `feature/12-mutasim-create-product-api` |
| Bug Fix | `fix/15-mutasim-product-validation` |
| Refactoring | `refactor/18-mutasim-product-service` |
| Documentation | `docs/20-mutasim-update-readme` |
| Testing | `test/22-mutasim-product-tests` |
| Configuration | `chore/25-mutasim-update-dependencies` |

## Important Rules

- Never push directly to `main`.
- Never force push to `main`.
- Never merge without at least 3 approvals.
- Always use **Squash and merge**.
- Always pull the latest `main` before creating a new branch.
- One ticket, one branch, one pull request.
- Include the ticket ID, your name, and ticket title in branch names.
- Include the ticket ID in commit messages.
- Always test your changes before pushing.
- Never approve a pull request without reviewing the code.
- Avoid modifying files unrelated to your assigned task.
- Never commit passwords, credentials, or API keys.
- Communicate with the team before modifying shared components.

---

## Useful Git Commands

| Command | Purpose |
|---|---|
| `git status` | Check repository status |
| `git branch` | Check local branches |
| `git branch -a` | Check all branches |
| `git checkout main` | Switch to main |
| `git pull origin main` | Pull latest changes |
| `git checkout -b branch-name` | Create and switch to a branch |
| `git add .` | Stage changes |
| `git commit -m "message"` | Commit changes |
| `git push` | Push changes |
| `git fetch origin` | Retrieve remote updates |
| `git diff` | View unstaged changes |
| `git log --oneline` | View commit history |
| `git remote -v` | Check repository connection |

---

**Team Invictus — One Team. One Vision. One Goal.**

---
