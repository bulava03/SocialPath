# SocialPath

A small social network built with Spring Boot and MySQL. Users create
profiles, add friends, join groups, publish posts with photos or video and
discuss them in threaded comments. Accounts are confirmed by phone and
email, and every signed-in device can be seen and signed out.

It comes in two versions that share the accounts and everything in them:

- **Web** — the site itself, for computers and phones.
- **Desktop** — a program for [Windows, Linux and macOS](#desktop-client)
  that works with the same server through its REST API.

Both can be recolored: five ready themes, light and dark, and one you make
yourself. A theme chosen in one version is there in the other.

| Own page | Comment thread |
|---|---|
| ![User page](docs/screenshots/user-page.png) | ![Feed with nested comments](docs/screenshots/feed.png) |
| **Group** | **Another user's page with a friend request** |
| ![Group page](docs/screenshots/group.png) | ![Another user's page](docs/screenshots/friend-request.png) |
| **Active sessions** | **Phone confirmation on sign-up** |
| ![Settings page, sessions tab](docs/screenshots/security-sessions.png) | ![Phone confirmation](docs/screenshots/phone-confirmation.png) |
| **Choosing a theme** | **Desktop version in the Ocean theme** |
| ![Appearance tab in the Dark theme](docs/screenshots/themes.png) | ![Desktop program](docs/screenshots/desktop.png) |

## Tech stack

- **Server and site** — Java 21 · Spring Boot 4.1 (Web MVC, Security,
  Validation, Data JPA) · MySQL 8.4 · Flyway · Thymeleaf · vanilla
  JavaScript · JWT · libphonenumber · ffmpeg
- **Desktop** — JavaFX 21 · AtlantaFX · Jackson · jpackage
- **Tests and delivery** — JUnit + Mockito · Testcontainers · Playwright ·
  Checkstyle · GitHub Actions · Docker

## Features

- **Profiles** — name, contacts, date of birth, country, city, education,
  workplace and an avatar. The owner chooses who sees the phone number and
  the email address: everyone, friends or only them.
- **Phone and email** — sign-up is finished with a 6-digit code sent to
  the phone; the email address is confirmed by a link in a letter. Once
  confirmed, either one can be used to sign in instead of the login.
  There is no real SMS provider: codes go to a demo phone page
  (`/dev/sms`), and letters to a local [Mailpit](https://mailpit.axllent.org/)
  inbox (or a real mailbox over SMTP, if configured).
- **Settings page** — password change, phone and email confirmation, and
  a list of active sessions (browser, system, IP, approximate location)
  where any other device can be signed out.
- **Themes** — Classic, Dark, Ocean, Forest, Rose, or one of your own: main
  color, a picture, a color or a photo behind the panels, transparency and
  corners. A theme is chosen in Settings, on the Appearance tab, works at once
  and belongs to the account, so the site and the desktop program look the
  same. It can also follow the device: Classic when that is light, Dark when
  it is dark. Text on buttons and links adjusts to the chosen color and stays
  readable.
- **Friends** — requests, accepting or declining, removal.
- **Groups** — the creator owns the group and appoints admins from its
  members; admins moderate posts and members. A group has a topic,
  a description and a website link.
- **Feed** — posts with up to five photos or one video, on a user page or
  in a group, with comments nested to any depth. The feed loads 20 posts
  at a time as you scroll, each with its 10 newest replies; older replies
  and replies to replies open with a button. When someone else publishes
  a post, the page offers to show it without a reload.
- **Reactions** — Like, Love, Haha, Wow and Sad under every post and comment,
  one from a person, which can be changed or taken back; in a group only
  members react. The number opens the list of people. Who reacted is kept for
  a year after the post; then only the numbers stay and the post takes no
  more reactions. The icons follow the colors of the theme.
- **Media** — avatars in any common format, HEIC and AVIF included, are
  cropped to a square and stored in two sizes. Videos in formats browsers
  can't play (MOV, AVI, MKV, …) are converted to MP4 by ffmpeg in a
  background queue.
- **Search** — one search box for people and groups.
- **Reports and appeals** — users report posts, comments and people, and
  follow what has become of their reports. The
  administrators' decisions about a user are listed with their reasons, and
  each can be appealed against, also when a block is already over. A bell in
  the header tells about deleted and restored posts, answers to appeals and
  closed reports.
- **Blocked accounts** — signing in still works, but leads to a screen about
  the block, from where it can be appealed against. Only a permanent block
  confirmed by three administrators leaves nothing but that screen.

## Running it

The only prerequisite is Docker:

```bash
docker compose up --build
```

| | |
|---|---|
| App | http://localhost:8080 |
| Demo phone (SMS codes) | http://localhost:8080/dev/sms |
| Test inbox (letters) | http://localhost:8025 |
| Admin server | http://localhost:8090 |

Flyway creates the schema on first start. Without Docker, start MySQL 8 on
`localhost:3306` and run `./mvnw spring-boot:run`.

Configuration comes from environment variables:

| Variable | Default | Purpose |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | `localhost`, `3306`, `socialpath` | MySQL connection |
| `DB_USER`, `DB_PASSWORD` | `root`, `root` | MySQL credentials |
| `DB_OWNER_PASSWORD`, `DB_SITE_PASSWORD`, `DB_ADMIN_PASSWORD`, `MONGO_OWNER_PASSWORD`, `MONGO_ADMIN_PASSWORD` | local-only values | Compose only: passwords of the databases' owners, the site and the admin server; set your own outside local use |
| `DELETED_POSTS_KEPT` | `P6M` | Admin server: how long a post deleted by an administrator can be restored |
| `SUPERADMIN_PASSWORD` | none | Compose only: password of the superadmin's program, at least 16 characters |
| `MEDIA_DIR` | `./media` | Uploaded files (a Docker volume in compose) |
| `JWT_SECRET` | dev-only value | Key for signing session tokens; set your own outside local use |
| `REACTIONS_NAMES_KEPT` | `P1Y` | How long after a post the names of those who reacted to it are kept |
| `SESSION_TIMEOUT` | `7d` | How long an unused session lives |
| `SMS_DEMO_INBOX` | `true` in compose | Turns on the demo phone page |
| `MAIL_*` | Mailpit | SMTP settings for a real mailbox (see `application.properties`) |
| `GEOIP_DATABASE` | `./geoip/dbip-city-lite.mmdb` | Offline IP location database; the Docker image downloads it |

## How it's built

- **Layers** — Thymeleaf renders whole pages and the HTML fragments that
  small JavaScript modules load and swap in; there is no front-end
  framework. Controllers are thin and pass work to services, which own
  validation, permission checks and transactions.
- **Feed queries** — the feed is loaded in portions: a few posts and at
  most a few replies under each, so a long discussion is never pulled in
  whole. A portion takes the same number of queries however many posts
  and replies it shows. Paging goes by id (`id < last shown`), so new
  posts don't shift what has already been loaded. The portion sizes are
  set in `application.properties` (`app.feed.*`).
- **Media** — files live on disk under generated names. The type is
  detected from the file's first bytes, not from its name, and file paths
  are checked so that a crafted id can't leave the media folder.

## REST API

A JSON API for clients other than the browser. Sign-in returns a token to
send as `Authorization: Bearer <token>`; it belongs to an ordinary session,
listed on the settings page. When a session is extended, the response
carries a fresh token in the `X-Auth-Token` header.

| Request | Purpose |
|---|---|
| `POST /api/auth/login` | Sign in with `{"login", "password"}` |
| `GET /api/auth/me` | The signed-in user |
| `POST /api/auth/logout` | End the session |
| `POST /api/registrations`, then `/{id}/confirm`, `/{id}/resend`, `DELETE /{id}` | Sign up and enter the phone code |
| `GET /api/reference` | Countries, phone codes, group topics |
| `GET /api/users/{login}`, `/friends`, `/groups` | A user's page and lists |
| `PUT`, `DELETE /api/users/{login}/friendship` | Send or accept a request; unfriend, cancel or decline |
| `GET /api/me/friend-requests` | Who asks to be friends |
| `GET /api/users/{login}/posts?before=`, `GET /api/groups/{id}/posts?before=` | A portion of a feed |
| `GET .../posts/latest` | The newest post by someone else |
| `POST /api/posts`, `GET`, `DELETE /api/posts/{id}` | Publish (with photos or a video), read and delete |
| `GET`, `POST /api/posts/{id}/replies` | A portion of the replies; reply |
| `PUT`, `DELETE /api/posts/{id}/reaction` | React with `{"kind"}`: `LIKE`, `LOVE`, `LAUGH`, `WOW` or `SAD`; take the reaction back |
| `GET /api/posts/{id}/reactions` | Who has reacted, 50 at a time |
| `POST /api/groups`, `GET`, `POST /api/groups/{id}` | Create, read and edit a group |
| `PUT`, `DELETE /api/groups/{id}/membership` | Join and leave |
| `GET /api/groups/{id}/members`, `DELETE /members/{login}` | Members |
| `PUT`, `DELETE /api/groups/{id}/admins/{login}` | Appoint and demote admins |
| `GET /api/search?text=` | People and groups |
| `POST /api/posts/{id}/reports`, `POST /api/users/{login}/reports` | Report with `{"reason", "comment"}` |
| `GET /api/me/moderation` | The block of the account, the number of unread notifications, and what else there is to see |
| `GET /api/me/reports` | Sent reports and their outcome |
| `GET /api/me/notifications`, `POST .../read` | Notifications |
| `GET /api/me/decisions`, `POST /api/me/decisions/{id}/appeal` | Administrators' decisions about the user; appeal with `{"text"}` |
| `GET`, `POST /api/me/profile` | Personal information |
| `POST /api/me/password` | Change the password |
| `GET /api/me/contacts`, `POST /phone/code`, `/phone/confirm`, `/email/link` | Confirm the phone and email |
| `GET`, `PUT /api/me/theme`, `POST /custom`, `GET /preview` | The theme, with its colors worked out |
| `GET`, `DELETE /api/me/sessions`, `DELETE /api/me/sessions/{id}` | Signed-in devices |

Portions continue with `before` set to `nextBefore` of the previous one.
Requests with files are `multipart/form-data`, the others JSON. Errors are
`{"error": "..."}` with a matching HTTP status.

## Desktop client

`desktop/` is a separate Maven project: a JavaFX program that works through
the REST API and does what the site does: feeds with nested replies, photos
and videos, friends, groups, search, themes, the profile and security
settings, reports and appeals.

The server's address is built into the program: `http://localhost:8080`
unless `-Dsocialpath.server=https://...` is given to Maven. The
`SOCIALPATH_SERVER` environment variable replaces it at run time. Plain
`http://` is accepted only for a server on the same computer. The session is
kept between starts; on Windows its token is encrypted for the current
Windows user.

```bash
./mvnw -f desktop/pom.xml javafx:run   # needs JDK 21 and a running server
./mvnw -f desktop/pom.xml test
```

Installers carry their own Java runtime, and each is built on its own system:

| System | Command | Result |
|---|---|---|
| Windows | `desktop/packaging/build.ps1 -Server https://...` | `.msi` (`-Type app-image` makes a folder that runs without installing) |
| Linux (Debian, Ubuntu) | `desktop/packaging/build.sh https://...` | `.deb` |
| macOS | `desktop/packaging/build.sh https://...` | `.dmg` |

CI builds them, installs and starts each one, and attaches the installers to
the run. The one for Macs with Apple silicon is made by a separate workflow,
"Desktop for Apple silicon", started by hand on the Actions page. The server's
address in both comes from the `SOCIALPATH_SERVER` repository variable. The
installers are not signed, so Windows and macOS warn about an unknown
developer at the first start.

## Administration

The site itself has no administrators: no such role, page or API. They work on
a server of their own, and are appointed from a desktop program. The three meet
only in the database, where each has an account with no more rights than it
needs.

| Part | Can | Cannot |
|---|---|---|
| **Site** | Add reports and appeals, show decisions | Learn who the administrators are, see their passwords, sessions or tasks |
| **Admin server** (`admin/`, Spring Boot) | Read posts, delete them, block users, consider appeals | Appoint administrators, see users' passwords and contacts, change what users wrote |
| **Superadmin's program** (`superadmin/`, JavaFX) | Appoint and remove administrators, read the log | See users' passwords, contacts and posts |

```bash
SUPERADMIN_PASSWORD=<16 characters or more> docker compose up --build
./mvnw -f superadmin/pom.xml javafx:run
```

- **Signing in** — appointing somebody shows a one-time code. With it they
  choose a password on the admin server, which has nothing to do with their
  account on the site. Sessions end after 30 minutes without a click, and
  at once when the administrator is removed.
- **Tasks** — all reports of the same thing make one task, given to the
  administrator with the fewest open ones, but never to somebody it is about
  or who reported it. The tasks of a removed administrator go to the others.
- **Decisions** — dismiss, delete the post, or block the user for a day, a
  week, a month or forever. Before deciding, the administrator sees how many
  posts of the user were deleted and how many times they were blocked, in all
  and month by month for the last six months; decisions found mistaken do not
  count. A block has reasons of its own (a serious violation, too many of
  them), not tied to one post; a deleted post has its own reason, and is a
  separate decision to appeal against. Either can be explained in words, and
  has to be when no usual reason fits.
- **Permanent block** — everything the user has written is deleted, and their
  other decisions and appeals are closed as final. Only the block itself can
  be appealed against. If it is lifted, the posts and the appeals come back.
- **Restoring** — a post deleted by an administrator is kept aside, with its
  replies, files and reactions, for six months (`DELETED_POSTS_KEPT`). It comes back
  exactly as it was when an appeal is satisfied, or when an administrator
  notices the mistake. After that it is deleted for good, unless an appeal is
  still open; only the text stays while the decision can be appealed against.
  What users delete themselves is deleted at once.
- **Lost subject** — an appeal for a deleted comment is closed without an
  answer when there is nowhere to restore the comment to: its author has
  deleted the post above it, that post was not restored in time, or three
  administrators have agreed that it stays deleted. Open reports about posts
  that are gone are closed as well.
- **Appeals** — a decision is final once three different administrators have
  found it right: the one who made it and two who rejected appeals. Each sees
  the whole chain of decisions about the user and can overturn several at
  once. Every answer has a written conclusion, which the user reads. An appeal
  is considered to the end even if the block is over or has been lifted.
- **Log** — appointments, decisions and assignments are three collections in
  MongoDB. An event is written to MySQL (`log_outbox`) in the transaction of
  the action itself, and a row is deleted only after MongoDB has confirmed it.
  No program can change the log. The superadmin also sees how many decisions
  of each administrator were appealed against and found mistaken.
- **Access** — the databases and the admin server are open only to the
  computer they run on. For the superadmin's program, open an SSH tunnel:
  `ssh -L 3307:127.0.0.1:3307 -L 27018:127.0.0.1:27018 <server>`. Put the
  admin server behind a VPN, on a host name of its own. The accounts and the
  schema are set up by the `setup` service before the others start.

## Database

MySQL with 26 tables, and MongoDB for the log. The schema is versioned with Flyway migrations;
Hibernate never changes it (`ddl-auto=none`).

- **`users`** — the login is the primary key: it never changes and is
  used in links and in every relation.
- **`friendships`** — a friendship is stored as two mirrored rows, one
  per direction, so "are they friends" is one indexed lookup from either
  side. Pending requests are in `friend_invites`.
- **`social_groups`**, **`group_members`**, **`group_admins`** — groups
  and their roles; the composite primary keys make joining and leaving
  a single `INSERT` or `DELETE`.
- **`publications`** — posts and comments in one table. A comment has
  a `parent_id` (what it answers), so threads can be nested to any depth,
  and a `root_id` (the post of its thread), which tells at once whether
  the thread is on a user page or in a group. Attached files are ordered
  rows in `publication_media`.
- **Deleting a thread** — a post or comment goes together with all its
  replies through the stored procedure `delete_thread`. MySQL's
  `ON DELETE CASCADE` stops at 15 nested levels, so the procedure deletes
  the replies itself, newest first. It returns the ids of the attached
  files, and the application removes them from disk after the
  transaction commits.
- **Confirmed phone and email** — a number or address may be typed by
  several accounts but confirmed by only one: a generated column holds it
  while it is confirmed (`NULL` otherwise) and has a unique key.
  `phone_codes` and `email_links` keep the pending code or link as a hash.
- **`publication_reactions`** — one row for a person and a post, for a year;
  then `forget_reactions` leaves only the numbers in
  **`publication_reaction_totals`**.
- **`user_themes`** — one row per user: the chosen theme by name and the
  settings of their own one. Kept out of `users`, which is loaded for every
  author and friend on a page, while only the viewer's theme is needed.
- **`user_sessions`** — one row per signed-in browser; the JWT carries its
  id. **`video_jobs`** — the queue of videos waiting for conversion.
  **`countries`** — ISO 3166 reference list.
- **`site_admins`** — administrators with the dates they were last appointed
  and removed; a generated column tells who is active. How they sign in is in
  `admin_accounts` and `admin_sessions`.
- **`reports`**, **`review_tasks`** — the site only adds reports, the admin
  server makes tasks of them. Unique keys on generated columns allow one open
  task per post or user.
- **`decisions`**, **`appeals`** — deleted posts and blocks, each with up to
  two appeals; **`notifications`** tell users about them. `users.ban` is the end of the longest block still in force.
- **`deleted_publications`**, **`deleted_publication_media`** and the same for
  reactions — posts that can
  still be restored. Stored procedures move a whole thread there and back, so
  the site's own queries don't have to know about deleted posts. The site
  doesn't serve files listed in `deleted_files`.

![Database schema](docs/db-schema.png)

The administrators' part:

![Administrators' part of the schema](docs/db-schema-admin.png)

## Security

- The JWT lives in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie and
  never reaches JavaScript.
- Each token points to a session row in the database, so signing out,
  ending a session or changing the password takes effect immediately.
- Passwords are hashed with BCrypt. SMS codes are stored as BCrypt hashes
  (10 minutes, 5 attempts), email links as SHA-256 hashes (24 hours,
  single use).
- A failed sign-in doesn't tell whether the login, number or address
  exists.
- Permissions are checked against stored data only: for example, where
  a comment may be posted is decided by the post it belongs to, not by ids
  sent from the browser.
- Error pages never show stack traces (only in the `dev` profile).
- IP locations come from the offline [DB-IP](https://db-ip.com) Lite
  database (CC BY 4.0), so addresses are not sent anywhere.

## Tests

- **Unit tests** (JUnit 5 + Mockito) — authentication and sessions,
  permission rules for groups and comments, feed assembly, media
  processing, validation.
- **Integration tests** (Testcontainers + MySQL) — repository queries,
  the thread-deleting procedure and Flyway migrations, including tests
  that check how a migration fills in data on an existing database.
  Others check what the database accounts can and cannot do.
- **Admin server tests** (JUnit, `admin/src/test`) — signing in, distribution
  of tasks, decisions, appeals, restoring of posts and the log, with real databases.
- **Superadmin program tests** (JUnit, `superadmin/src/test`) — appointing
  and removing in its real window, up to signing in with the code.
- **Browser tests** (Playwright, `e2e/`) — sign-up with phone and email
  confirmation, profile, feed, comments, groups and roles, friends,
  search, sessions, themes and uploads, reports, the admin server and
  appeals.
- **Desktop tests** (JUnit, `desktop/src/test`) — the main scenarios
  of the browser tests against the same server, in the program's real
  windows: sign-up and saved session, feed with photos, videos and replies,
  friends, groups and roles, profile and avatar, phone and email
  confirmation, search, sessions, themes, reports and appeals. Its own parts have unit tests
  as well.

GitHub Actions runs everything on each push to `main` and on pull requests:
unit and integration tests with Checkstyle, then the browser and desktop
tests against the app started with Docker Compose.

```bash
./mvnw verify              # unit + integration tests (needs Docker)
./mvnw -f admin/pom.xml verify

cd e2e                     # browser tests
npm ci
npx playwright install chromium
npm run stack:up           # a separate stack, the app on port 8081
npx playwright test
../mvnw -f ../desktop/pom.xml test -Pe2e   # desktop tests, on the same stack
../mvnw -f ../superadmin/pom.xml test -Pe2e   # superadmin program tests, too
npm run stack:down         # removes it together with the test data
```

The browser and desktop tests use their own Compose project
(`docker-compose.e2e.yml`), so they never touch the data on port 8080. The screenshots of the site above
are made by `npm run screenshots` in `e2e/`, which fills that empty stack with
demo data and captures the pages. The database diagrams are drawn from
`docs/db-schema*.html` by `npm run db-schema`.

## License

[MIT](LICENSE)
