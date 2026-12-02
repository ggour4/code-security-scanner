import sqlite3

conn = sqlite3.connect("app.db")
cursor = conn.cursor()


# ---------- Vulnerable: must be detected ----------

def concat_three_parts(name):
    # ruleid: sql-injection
    conn.execute("SELECT * FROM users WHERE name = '" + name + "'")


def concat_two_parts(user_id):
    # ruleid: sql-injection
    cursor.execute("SELECT * FROM users WHERE id = " + user_id)


def concat_in_variable(name):
    # ruleid: sql-injection
    query = "SELECT * FROM users WHERE name = '" + name + "'"
    conn.execute(query)


def fstring(name):
    # ruleid: sql-injection
    conn.execute(f"SELECT * FROM users WHERE name = '{name}'")


def fstring_in_variable(name):
    # ruleid: sql-injection
    query = f"SELECT * FROM users WHERE name = '{name}'"
    conn.execute(query)


def percent_operator(name):
    # ruleid: sql-injection
    conn.execute("SELECT * FROM users WHERE name = '%s'" % name)


def format_method(name):
    # ruleid: sql-injection
    conn.execute("SELECT * FROM users WHERE name = '{}'".format(name))


# ---------- Safe: must NOT be detected ----------

def parameterized_qmark(name):
    # ok: sql-injection
    conn.execute("SELECT * FROM users WHERE name = ?", (name,))


def parameterized_percent_s(name):
    # ok: sql-injection
    cursor.execute("SELECT * FROM users WHERE name = %s", (name,))


def constant_query():
    # ok: sql-injection
    conn.execute("SELECT * FROM users ORDER BY name")


def fstring_without_placeholders():
    # ok: sql-injection
    conn.execute(f"SELECT * FROM users")