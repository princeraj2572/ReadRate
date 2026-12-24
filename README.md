# ReadRate

A site for rating and reviewing books, with reading history, reading lists, personal recommendations and genre rankings. Java, Spring Boot and MySQL.

![The home page: a year of reading drawn as a shelf of book spines](screenshots/home.jpg)

## Features

- **Catalogue**: 91 books to start with, search by title or author, ten genres, and a form to add what's missing
- **Ratings and reviews**: one to five stars with an optional review, and the spread of ratings on every book
- **Reading history as a shelf**: each finished book is a spine, as thick as its page count and as tall as your rating, coloured by genre. Books can be read more than once
- **Reading lists**: everyone has "Want to read"; make as many others as you like, private or shared by link
- **Recommendations that explain themselves**: "Readers who liked Dune liked this too"
- **Genre rankings** that a single 5-star rating can't win
- **Motion with a purpose**: books land on your shelf, and a cover flies from the list to its page. Short fades instead for people who ask their system for less motion
- Light and dark theme, works on phones and with a keyboard

## Screenshots

Taken with the `demo` profile, so the readers and reviews are made up.

| | |
|---|---|
| **Welcome**<br>![Welcome](screenshots/welcome.jpg) | **Books**<br>![Books](screenshots/books.jpg) |
| **A book**<br>![A book](screenshots/book.jpg) | **For you**<br>![For you](screenshots/for-you.jpg) |
| **Reading history**<br>![Reading history](screenshots/reading-history.jpg) | **Reading lists**<br>![Reading lists](screenshots/reading-lists.jpg) |
| **A reading list**<br>![A reading list](screenshots/reading-list.jpg) | **Rankings**<br>![Rankings](screenshots/rankings.jpg) |
| **Genre ranking**<br>![Genre ranking](screenshots/genre-ranking.jpg) | **Add a book**<br>![Add a book](screenshots/add-a-book.jpg) |
| **Create an account**<br>![Create an account](screenshots/create-an-account.jpg) | **Sign in**<br>![Sign in](screenshots/sign-in.jpg) |
| **Page not found**<br>![Page not found](screenshots/page-not-found.jpg) |  |

## Getting started

You need Java 17 or newer and [Docker](https://www.docker.com/), which runs MySQL for you.

```shell
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

In Windows PowerShell, type `.\mvnw.cmd` instead of `./mvnw` and put quotes around the `-D` part. Open `http://localhost:8080` and sign in as `demo` with the password `demo-reader`.

The `demo` profile fills an empty database with made-up readers and reviews. Leave it out to start with just the catalogue:

```shell
./mvnw spring-boot:run
```

The data is kept in a Docker volume. `docker compose down -v` deletes it.

## Tests

```shell
./mvnw test
```

The tests start their own MySQL in Docker and don't touch your data.

## Running it for real

Build with `./mvnw package`, then run `java -jar target/readrate-0.0.1-SNAPSHOT.jar` with these variables. The tables are created on the first start.

| Variable | Example |
|---|---|
| `DATABASE_URL` | `jdbc:mysql://db.example.com:3306/readrate` |
| `DATABASE_USER` | `readrate` |
| `DATABASE_PASSWORD` | a long random password |

Serve it over HTTPS, and never use the `demo` profile there: its password is public.

## How it works

**Rankings.** Every book starts with ten votes of 3.5, and its score is the average including those. Two perfect ratings give 3.75, while 200 ratings averaging 4.6 give 4.55.

**Recommendations.** For each book you haven't read, three things are added up: how often readers who liked the same books as you also liked this one, how you rate its genres, and its score.

**Code.** One package per feature in `src/main/java/com/readrate`: `account`, `book`, `review`, `reading`, `list`, `ranking`, `recommend`, `home` and `demo`. The database tables are in `src/main/resources/db/migration`.

## Credits

Covers come from [Open Library](https://openlibrary.org). The typefaces are [Literata](https://github.com/googlefonts/literata) and [Atkinson Hyperlegible Next](https://www.brailleinstitute.org/freefont/), both under the SIL Open Font License, and the icons are [Phosphor](https://phosphoricons.com) (MIT).
