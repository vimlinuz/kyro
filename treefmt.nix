{
  projectRootFile = "flake.nix";
  programs.nixfmt.enable = true;
  programs.ktlint.enable = true;
  programs.ruff-format.enable = true;
  programs.prettier.enable = true;
  settings.global.excludes = [
    "flake.lock"
    "skills-lock.json"
    ".agents/skills/find-skills/*"
    ".agents/skills/git-commit/*"
    ".agents/skills/no-ai-slop-ui/*"
    ".agents/skills/enhance-prompt/*"
    ".agents/skills/mobile-android-design/*"
    ".agents/skills/android-profiler/*"
    ".agents/skills/jetpack-compose-performance/*"
    "vendor/*"
    "build/*"
    "*/build/*"
    ".env*"
    "secrets/*"
  ];
}
