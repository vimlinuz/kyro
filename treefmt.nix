{
  projectRootFile = "flake.nix";
  programs.nixfmt.enable = true;
  programs.prettier.enable = true;
  settings.global.excludes = [
    "flake.lock"
    "skills-lock.json"
    ".agents/skills/find-skills/*"
    ".agents/skills/git-commit/*"
    "vendor/*"
    "build/*"
    "*/build/*"
    ".env*"
    "secrets/*"
  ];
}
