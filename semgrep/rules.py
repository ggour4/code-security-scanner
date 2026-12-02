import sqlite3
import os
import subprocess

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



# ========== Command injection ==========

# ---------- Vulnerable: must be detected ----------

def os_system_concat(filename):
    # ruleid: command-injection
    os.system("cat " + filename)


def os_system_fstring(host):
    # ruleid: command-injection
    os.system(f"ping -c 1 {host}")


def os_popen_concat(host):
    # ruleid: command-injection
    os.popen("nslookup " + host)


def subprocess_run_shell_true(host):
    # ruleid: command-injection
    subprocess.run(f"ping -c 1 {host}", shell=True)


def subprocess_check_output_shell_true(path):
    # ruleid: command-injection
    subprocess.check_output("ls " + path, shell=True)


def os_system_in_variable(host):
    # ruleid: command-injection
    command = f"ping -c 1 {host}"
    os.system(command)


# ---------- Safe: must NOT be detected ----------

def subprocess_run_list(host):
    # ok: command-injection
    subprocess.run(["ping", "-c", "1", host])


def subprocess_run_list_shell_false(host):
    # ok: command-injection
    subprocess.run(["ping", "-c", "1", host], shell=False)


def os_system_constant():
    # ok: command-injection
    os.system("clear")


def subprocess_shell_true_constant():
    # ok: command-injection
    subprocess.run("ls -la", shell=True)