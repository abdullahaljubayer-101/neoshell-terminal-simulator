# 💻 NeoShell

A practice terminal for people who are scared of the terminal. Pick Windows, macOS or Linux, type any command you like, and nothing on your real computer changes.

**🔗 Try it in your browser: https://abdullahaljubayer-101.github.io/neoshell-terminal-simulator/**

![Linux terminal in NeoShell](screenshots/linux.png)

## ✨ What it can do

- 🖥️ **Three terminals**: Windows CMD, macOS Zsh and Linux Bash, each with its own colors, prompt, folders and commands
- 🗂️ **A pretend file system** that lives only in memory, so even `rm -r` is safe
- ↪️ **Save output to a file** with `>` and `>>`
- ⭐ **Pick many files** with `*`, like `cp *.txt Documents`
- 📝 **A small editor** that works like nano: `nano notes.txt`
- ⌨️ **Real terminal keys**: Tab finishes names, Up brings back old commands, Ctrl+C cancels the line

| Start screen | Windows CMD | Editor |
| --- | --- | --- |
| ![Start screen](screenshots/start.png) | ![Windows terminal](screenshots/windows.png) | ![Editor](screenshots/nano.png) |

## ⌨️ Commands

| What you want | macOS and Linux | Windows |
| --- | --- | --- |
| See files | `ls` `ls -l` `ls -a` | `dir` |
| Change folder | `cd` | `cd` |
| See where you are | `pwd` | `cd` |
| Make a folder | `mkdir` `mkdir -p` | `mkdir` |
| Make an empty file | `touch` | |
| Read a file | `cat` | `type` |
| Edit a file | `nano` | `nano` (added for practice) |
| Copy | `cp` `cp -r` | `copy` |
| Move or rename | `mv` | `move` |
| Delete | `rm` `rm -r` `rmdir` | `del` `rmdir /s` |
| Print text | `echo` | `echo` |
| User and system | `whoami` `uname` | `whoami` `ver` |
| Clear, help, leave | `clear` `help` `exit` | `cls` `help` `exit` |

Pipes (`|`) and running two commands on one line (`&&`) don't work yet. NeoShell tells you so when you try.

## 🚀 Run it on your computer

You need [Java](https://adoptium.net) 17 or newer and [Maven](https://maven.apache.org).

```bash
mvn package
java -jar target/neoshell.jar
```

Or open the folder in IntelliJ IDEA and run `Main.java`.

## 📁 Where things are

| Place | What is there |
| --- | --- |
| `src/main/java/com/neoshell/shell/` | The commands and the pretend file system |
| `src/main/java/com/neoshell/ui/` | The windows: start screen, terminal and editor |
| `src/test/` | Tests for the commands |
| `web/` | The page for the browser demo |

A typed line goes to `CommandEngine`. It asks `WindowsShell` or `UnixShell` to run it, they work on `VirtualFileSystem`, and the window only shows the result.

## 🧰 Built with

Java, Swing, Maven and JUnit. The browser demo is the same Java app, running with [CheerpJ](https://cheerpj.com).

## 👥 Team

- **Abdullah Al Jubayer** (team leader)
- **Nazmul Huda Ashik**

## 📄 License

[MIT](LICENSE)

---

Made by **Abdullah Al Jubayer** and team · [GitHub](https://github.com/abdullahaljubayer-101) · [Portfolio](https://abdullahaljubayer.com)
