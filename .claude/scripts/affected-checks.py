#!/usr/bin/env python3
import argparse
import os
import re
import subprocess
import sys
from pathlib import Path

GLOBAL_PREFIXES = ("build-logic/", "gradle/", "config/")
GLOBAL_FILES = {
    "settings.gradle.kts",
    "build.gradle.kts",
    "gradle.properties",
    "gradlew",
    "gradlew.bat",
    "versions.properties",
}
KMP_PLUGINS = ("gasguru.kmp.library", "gasguru.kmp.compose.library")
ANDROID_LIB_PLUGINS = ("gasguru.android.library",)
APP_PLUGINS = ("gasguru.android.application",)
IOS_SOURCE_SET = re.compile(r"/src/(ios|apple|native)[A-Za-z]*/")
ANDROID_SOURCE_SET = re.compile(r"/src/(android[A-Za-z]*|main)/")
TEST_SOURCE_SET = re.compile(r"/src/[A-Za-z]*[Tt]est[A-Za-z]*/")
COMPOSE_APP = ":composeApp"
ANDROID_APP = ":app"
ANDROID_BUILD = ":app:assembleProdDebug"
IOS_COMPILE = ":composeApp:compileKotlinIosSimulatorArm64"
FULL_PASS_TASKS = [
    "codeCheck",
    "test",
    "-x",
    ":app:test",
    ":app:testProdDebugUnitTest",
    "jvmTest",
    ANDROID_BUILD,
    "--continue",
]


def git(root, *args):
    result = subprocess.run(["git", "-C", str(root), *args], capture_output=True, text=True)
    if result.returncode != 0:
        sys.exit(f"ERROR: git {' '.join(args)}\n{result.stderr.strip()}")
    return result.stdout


def changed_files(root, base, with_untracked):
    merge_base = git(root, "merge-base", base, "HEAD").strip()
    tracked = git(root, "diff", "--name-only", "--no-renames", merge_base).splitlines()
    untracked = git(root, "ls-files", "--others", "--exclude-standard").splitlines() if with_untracked else []
    return merge_base, sorted({f for f in tracked + untracked if f})


def read_modules(root):
    settings = (root / "settings.gradle.kts").read_text()
    paths = re.findall(r'include\(\s*"(:[^"]+)"\s*\)', settings)
    modules = {}
    for path in paths:
        build_file = root / path[1:].replace(":", "/") / "build.gradle.kts"
        modules[path] = build_file.read_text() if build_file.exists() else ""
    return modules


def module_kind(path, build_script):
    plugins = set(re.findall(r"libs\.plugins\.([A-Za-z0-9_.]+)", build_script))
    plugins = {p.replace(".asProvider()", "") for p in plugins}
    if any(p in plugins for p in APP_PLUGINS):
        return "app"
    if any(p in plugins for p in KMP_PLUGINS):
        return "kmp_no_jvm" if path == COMPOSE_APP else "kmp"
    if any(p in plugins for p in ANDROID_LIB_PLUGINS):
        return "android_lib"
    return None


def accessor(path):
    return ".".join(
        re.sub(r"[-_](.)", lambda m: m.group(1).upper(), part) for part in path[1:].split(":")
    )


def dependencies(modules):
    by_accessor = {accessor(path): path for path in modules}
    graph = {}
    for path, script in modules.items():
        refs = set(re.findall(r"projects\.([A-Za-z0-9_.]+?)(?:\)|\.asProvider|\s|,)", script))
        refs |= set(re.findall(r'project\(\s*"(:[^"]+)"\s*\)', script))
        graph[path] = {by_accessor.get(r, r) for r in refs if by_accessor.get(r, r) in modules} - {path}
    return graph


def exported_by_compose_app(modules):
    by_accessor = {accessor(path): path for path in modules}
    refs = re.findall(r"export\(\s*projects\.([A-Za-z0-9_.]+)\s*\)", modules.get(COMPOSE_APP, ""))
    return {by_accessor[r] for r in refs if r in by_accessor}


def owner(path, modules):
    best = None
    for module in modules:
        prefix = module[1:].replace(":", "/") + "/"
        if path.startswith(prefix) and (best is None or len(prefix) > len(best[1])):
            best = (module, prefix)
    return best[0] if best else None


def dependents_of(sources, graph):
    reverse = {m: set() for m in graph}
    for module, deps in graph.items():
        for dep in deps:
            reverse[dep].add(module)
    seen, stack = set(), list(sources)
    while stack:
        for parent in reverse.get(stack.pop(), ()):
            if parent not in seen:
                seen.add(parent)
                stack.append(parent)
    return seen - set(sources)


def test_tasks(module, kind):
    if kind == "app":
        return [f"{module}:testProdDebugUnitTest"]
    if kind == "kmp":
        return [f"{module}:testDebugUnitTest", f"{module}:jvmTest"]
    if kind in ("kmp_no_jvm", "android_lib"):
        return [f"{module}:testDebugUnitTest"]
    return []


def run_gradle_summary(scripts, root, args, dry_run):
    command = [str(scripts / "gradle-summary.sh"), *args]
    if dry_run:
        print("Would run: " + " ".join(command[1:]))
        return 0
    sys.stdout.flush()
    os.chdir(root)
    os.execv(command[0], command)


def main():
    parser = argparse.ArgumentParser(
        description="Run the Gradle checks that a diff against a base ref can break in GasGuru."
    )
    parser.add_argument(
        "base",
        nargs="?",
        default="origin/develop",
        help="Base ref, e.g. origin/develop or origin/feature/my-branch (default: origin/develop)",
    )
    parser.add_argument(
        "--changed-only",
        action="store_true",
        help="Only codeCheck and unit tests of the changed modules",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Print the Gradle tasks without running them",
    )
    options = parser.parse_args()

    root = Path(git(Path.cwd(), "rev-parse", "--show-toplevel").strip())
    scripts = Path(__file__).resolve().parent
    merge_base, files = changed_files(root, options.base, options.changed_only)
    modules = read_modules(root)
    graph = dependencies(modules)
    kinds = {m: module_kind(m, s) for m, s in modules.items()}

    print(f"Base: {options.base} (merge-base {merge_base[:10]}), {len(files)} changed files")

    global_files = [f for f in files if f in GLOBAL_FILES or f.startswith(GLOBAL_PREFIXES)]
    if global_files and not options.changed_only:
        print(f"Global build files changed ({', '.join(global_files[:5])}): running the full pass")
        return run_gradle_summary(scripts, root, FULL_PASS_TASKS, options.dry_run)
    if global_files:
        print(f"Ignored in --changed-only: {', '.join(global_files[:5])}")

    owned = {}
    for f in files:
        module = owner(f, modules)
        if module:
            owned.setdefault(module, []).append(f)

    unknown = [m for m in owned if kinds[m] is None]
    if unknown and not options.changed_only:
        print(f"Modules without a known convention plugin ({', '.join(unknown)}): running the full pass")
        return run_gradle_summary(scripts, root, FULL_PASS_TASKS, options.dry_run)

    changed = sorted(m for m in owned if kinds[m] is not None)
    ios_app_changed = any(f.startswith("iosApp/") for f in files)
    if not changed and not ios_app_changed:
        print("NOTHING TO CHECK: the diff touches no Gradle module")
        return 0

    tasks = []
    if options.changed_only:
        for module in changed:
            tasks.append(f"{module}:codeCheck")
            tasks += test_tasks(module, kinds[module])
        print(f"Changed modules: {', '.join(changed) or 'none'}")
    else:
        build_scripts = [f for f in files if f.endswith("build.gradle.kts") and owner(f, modules)]
        exported = exported_by_compose_app(modules)
        android_reasons = build_scripts + [
            f
            for f in files
            if owner(f, modules)
            and (
                f.startswith("app/")
                or ANDROID_SOURCE_SET.search("/" + f)
                or f.endswith("AndroidManifest.xml")
            )
        ]
        ios_reasons = [
            f for f in build_scripts if kinds[owner(f, modules)] in ("kmp", "kmp_no_jvm")
        ] + [
            f
            for f in files
            if f.startswith(("iosApp/", "composeApp/"))
            or IOS_SOURCE_SET.search("/" + f)
            or owner(f, modules) in exported
        ]
        api_changed = [
            m for m in changed if any(not TEST_SOURCE_SET.search("/" + f) for f in owned[m])
        ]
        dependents = sorted(
            m for m in dependents_of(api_changed, graph) if kinds[m] is not None and m not in changed
        )
        for module in changed:
            tasks.append(f"{module}:codeCheck")
            tasks += test_tasks(module, kinds[module])
        for module in dependents:
            tasks += test_tasks(module, kinds[module])
        if android_reasons:
            tasks.append(ANDROID_BUILD)
        run_ios = bool(ios_reasons) and sys.platform == "darwin"
        if run_ios:
            tasks.append(IOS_COMPILE)
        print(f"Changed modules: {', '.join(changed) or 'none'}")
        print(f"Dependent modules: {', '.join(dependents) or 'none'}")
        print(f"Android build: {'yes, ' + android_reasons[0] if android_reasons else 'no'}")
        if ios_reasons and not run_ios:
            print(f"iOS compilation: skipped (non-macOS host, trigger: {ios_reasons[0]})")
        else:
            print(f"iOS compilation: {'yes, ' + ios_reasons[0] if run_ios else 'no'}")

    if ios_app_changed:
        print("iosApp/ changed: Gradle compiles KMP targets only; validate Swift changes with Xcode")

    if not tasks:
        print("NOTHING TO CHECK: no Gradle tasks selected")
        return 0

    return run_gradle_summary(scripts, root, [*dict.fromkeys(tasks), "--continue"], options.dry_run)


if __name__ == "__main__":
    sys.exit(main())
