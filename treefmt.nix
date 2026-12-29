{
  projectRootFile = "flake.nix";
  programs.nixfmt.enable = true;
  programs.ktlint.enable = true;
  programs.prettier.enable = true;
  settings.global.excludes = [
    "flake.lock"
    "skills-lock.json"
    ".agents/skills/find-skills/*"
    ".agents/skills/git-commit/*"
    ".agents/skills/no-ai-slop-ui/*"
    "vendor/*"
    "build/*"
    "*/build/*"
    ".env*"
    "secrets/*"
  ];
}
