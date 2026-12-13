# User manual

Northwind Task Manager keeps the tasks of a small team in one list. This manual is for the people who use it.
How to install and start it is described in the [README](../README.md).

There are two roles:

| Role | Who | What you can do |
|---|---|---|
| **Assigner** | team lead | see all tasks, create, edit, give to someone else, delete, filter, change any status |
| **Assignee** | team member | see your own tasks, move them forward, read the history, write comments |

## 1. Sign in and sign out

Open <http://localhost:4200>. You are sent to the sign-in page. Type your user name and password and press **Sign In**.
The demo passwords are explained in the [README](../README.md#demo-logins).

![Sign-in page](images/manual/01-sign-in.png)

Your name and role are shown at the top right. **Logout** ends the session: the next visit asks for the password again.

## 2. The task list

The list shows the newest task first. A team lead sees **All tasks**:

![All tasks, as the assigner sees them](images/manual/02-all-tasks.png)

A team member sees **My tasks**, only the tasks given to them. The column **Assigned by** says who gave the task.

![My tasks, as an assignee sees them](images/manual/06-my-tasks.png)

A row with a red bar and the word **Overdue** is past its due date and not yet done. A task due today is not overdue.

## 3. Statuses

A team member moves a task along these steps:

```mermaid
flowchart TD
    A[To do] --> B[In progress]
    B --> C[Done]
    B --> D[Blocked]
    D --> B
```

To change a status, open the drop-down in the **Status** column and pick the new one. Only the steps you are allowed
to take are offered. A finished task has no drop-down for a team member. A team lead may set any status, for example
to reopen a finished task.

![Choosing a new status](images/manual/07-change-status.png)

If somebody else changed the same task while you were looking at it, you get a message and the list is loaded again.
Check the new state and repeat your change if it is still needed.

## 4. Task details, history and comments

Press the title of a task to open its details: description, priority, due date, who it is assigned to, the history of
all status changes and the comments.

![Task details with history and comments](images/manual/08-task-details.png)

To add a comment, type in **Add a comment** and press **Add comment** (at most 2000 characters). Comments cannot be
edited or deleted.

## 5. For team leads

### Create a task

Press **New task** and fill in the form. Title (at most 200 characters), priority, due date and assignee are required;
the description (at most 5000 characters) is optional. A new task always starts as **To do**.

![The form for a new task](images/manual/04-new-task.png)

### Edit a task or give it to someone else

Press **Edit** on the row, change the fields and press **Save changes**. If you choose another assignee, the task moves
to their list with its whole history and comments, and the previous assignee no longer sees it.

### Delete a task

Press **Delete** and confirm. The task is removed together with its history and comments. This cannot be undone.

![Confirmation before deleting](images/manual/05-delete.png)

### Filter the list

Use **Status** and **Assignee** above the list. **Clear filters** shows everything again.

![Filtering by status](images/manual/03-filters.png)

## 6. If something goes wrong

| What you see | What to do |
|---|---|
| The sign-in page comes back | Your session ended; sign in again. |
| "This task no longer exists" | Somebody deleted it or gave it to someone else; the list is up to date again. |
| "The tasks could not be loaded" | Press **Try again**. If it stays, tell whoever runs the application. |
| "Assignee list unavailable" | The sign-in server cannot be reached; try again later. |
