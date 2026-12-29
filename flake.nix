{
  description = "Kyro Launcher development environment";

  inputs = {
    nixpkgs.url = "github:NixOS/nixpkgs/nixpkgs-unstable";
    treefmt-nix = {
      url = "github:numtide/treefmt-nix";
      inputs.nixpkgs.follows = "nixpkgs";
    };
  };

  outputs =
    {
      self,
      nixpkgs,
      treefmt-nix,
    }:
    let
      forSystems = nixpkgs.lib.genAttrs [
        "x86_64-linux"
        "aarch64-linux"
        "aarch64-darwin"
        "x86_64-darwin"
      ];
      perSystem = forSystems (
        system:
        let
          pkgs = nixpkgs.legacyPackages.${system};
          fmt = treefmt-nix.lib.evalModule pkgs ./treefmt.nix;
        in
        {
          shell = pkgs.mkShell {
            inputsFrom = [ fmt.config.build.devShell ];
            packages = [ pkgs.skills ];
          };
          formatter = fmt.config.build.wrapper;
          formatting = fmt.config.build.check self;
        }
      );
    in
    {
      devShells = forSystems (system: {
        default = perSystem.${system}.shell;
      });
      formatter = forSystems (system: perSystem.${system}.formatter);
      checks = forSystems (system: {
        inherit (perSystem.${system}) formatting;
      });
    };
}
