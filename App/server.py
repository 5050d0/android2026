"""Run python3 server.py [401|404|409|429|500|timeout|json] [page]."""
import json
import secrets
import shlex
import sys
from threading import Lock, Thread
from uuid import uuid4
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlsplit

groups = ("Work", "Personal", "Other")
entries = {
    i + 1: dict(id=f"10000000-0000-4000-8000-{i:012}", issuer=name,
         username=f"user{i}@example.org", group=groups[i % 3],
         period=(15, 30, 60)[i % 3])
    for i, name in enumerate(("GitLab", "Google", "Steam", "Dropbox", "GitHub", "Slack", "Zoom"))
}


lock = Lock()


def with_codes(rows):
    with lock:
        now = int(time.time())
        for row in rows:
            period = row["period"]
            expires = now - now % period + period
            if row.get("expiresAt") != expires:
                row.update(code=f"{secrets.randbelow(1_000_000):06}", expiresAt=expires)
        return [row.copy() for row in rows]


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass  # Keep search terms out of logs.

    def do_GET(self):
        url = urlsplit(self.path)
        if url.path != "/entries":
            return self.send_error(404)
        if self.headers.get("Authorization") != "Bearer demo":
            return self.send_error(401)
        args = parse_qs(url.query)
        try:
            page = int(args["page"][0])
            limit = int(args["limit"][0])
            if page < 1 or not 1 <= limit <= 100:
                raise ValueError
        except (KeyError, ValueError):
            return self.send_error(400)
        mode = sys.argv[1] if len(sys.argv) > 1 else ""
        if len(sys.argv) > 2 and page != int(sys.argv[2]):
            mode = ""
        if mode.isdigit():
            return self.send_error(int(mode))
        if mode == "timeout":
            time.sleep(10)
            return
        query = args.get("query", [""])[0].casefold()
        group = args.get("group", ["All"])[0]
        with lock:
            snapshot = list(entries.values())
        rows = [e for e in snapshot if group in ("All", e["group"])
                and any(query in e[k].casefold() for k in ("issuer", "username"))]
        if "id" in args:
            rows = [e for e in rows if e["id"] in args["id"]]
        end = page * limit
        body = dict(items=with_codes(rows[end-limit:end]), hasMore=end < len(rows))
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(b"{" if mode == "json" else json.dumps(body).encode())


HELP = """list                                  показать записи
add "Имя сервиса" логин [группа] [сек] добавить запись
delete номер                          удалить запись
help                                  показать команды
exit                                  остановить сервер
Группы: Work, Personal, Other. По умолчанию Other, 30 секунд.
Изменения хранятся до перезапуска сервера."""


def show_entries():
    with lock:
        rows = list(entries.items())
    print(f"{'№':>3}  {'Сервис':18} {'Логин':28} {'Группа':10} Период")
    for number, row in rows:
        print(f"{number:3}  {row['issuer']:18} {row['username']:28} "
              f"{row['group']:10} {row['period']} с")


def console():
    next_number = max(entries, default=0) + 1
    print(HELP)
    show_entries()
    while True:
        try:
            parts = shlex.split(input("> "))
            if not parts:
                continue
            command, *args = parts
            if command == "exit":
                return
            if command == "help":
                print(HELP)
            elif command == "list":
                show_entries()
            elif command == "add" and 2 <= len(args) <= 4:
                issuer, username = (value.strip() for value in args[:2])
                group = args[2].capitalize() if len(args) >= 3 else "Other"
                period = int(args[3]) if len(args) == 4 else 30
                if not issuer or not username or group not in groups or not 1 <= period <= 86400:
                    raise ValueError
                with lock:
                    entries[next_number] = dict(id=str(uuid4()), issuer=issuer, username=username,
                                                group=group, period=period)
                print(f"Добавлена запись №{next_number}: {issuer} ({username})")
                next_number += 1
            elif command == "delete" and len(args) == 1:
                with lock:
                    row = entries.pop(int(args[0]), None)
                if row:
                    print(f"Удалена запись: {row['issuer']} ({row['username']})")
                else:
                    print("Записи с таким номером нет.")
            else:
                print("Проверьте команду. Справка: help")
        except ValueError:
            print("Проверьте аргументы, кавычки и период (1–86400 секунд). Справка: help")


if __name__ == "__main__":
    with ThreadingHTTPServer(("127.0.0.1", 8080), Handler) as server:
        print("Сервер запущен на http://127.0.0.1:8080")
        thread = Thread(target=server.serve_forever, daemon=True)
        thread.start()
        try:
            try:
                console()
            except EOFError:
                thread.join()
        except KeyboardInterrupt:
            print()
        finally:
            server.shutdown()
