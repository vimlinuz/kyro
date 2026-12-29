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
          pkgs = import nixpkgs {
            inherit system;
            config = {
              allowUnfree = true;
              android_sdk.accept_license = true;
            };
          };
          hasSdk = system != "aarch64-linux";
          buildToolsVersion = "36.0.0";
          sdk =
            (pkgs.androidenv.composeAndroidPackages {
              platformVersions = [ "37.1" ];
              buildToolsVersions = [ buildToolsVersion ];
              includeEmulator = false;
            }).androidsdk;
          androidHome = "${sdk}/libexec/android-sdk";
          buildTools = "${androidHome}/build-tools/${buildToolsVersion}";
          fmt = treefmt-nix.lib.evalModule pkgs ./treefmt.nix;
        in
        {
          shell = pkgs.mkShell {
            inputsFrom = [ fmt.config.build.devShell ];
            packages = [
              pkgs.skills
              pkgs.python3
              pkgs.actionlint
              pkgs.jdk21_headless
              pkgs.gradle
            ]
            ++ pkgs.lib.optional hasSdk sdk;
            JAVA_HOME = pkgs.jdk21_headless.home;
            shellHook = pkgs.lib.optionalString hasSdk ''
              export ANDROID_HOME="${androidHome}"
              export ANDROID_SDK_ROOT="$ANDROID_HOME"
              export PATH="${buildTools}:$ANDROID_HOME/platform-tools:$PATH"
              # Gradle's AAPT2 needs a compatible dynamic loader on NixOS.
              if [[ -e /etc/NIXOS && ! -x "''${NIX_LD:-}" ]]; then
                export GRADLE_OPTS="''${GRADLE_OPTS:-} -Dorg.gradle.project.android.aapt2FromMavenOverride=${buildTools}/aapt2"
              fi
            '';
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
