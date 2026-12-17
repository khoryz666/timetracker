{
  description = "Waypoint, a three-button timer for your day";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs =
    { self, nixpkgs }:
    let
      system = "x86_64-linux";
      pkgs = import nixpkgs {
        inherit system;
        config = {
          allowUnfree = true;
          android_sdk.accept_license = true;
        };
      };

      platform = "35";
      buildTools = "35.0.0";
      sdk = args: (pkgs.androidenv.composeAndroidPackages ({
        platformVersions = [ platform ];
        buildToolsVersions = [ buildTools ];
        includeEmulator = false;
        includeNDK = false;
        includeCmake = false;
        includeSources = false;
      } // args)).androidsdk;

      # Everything build.sh needs. The app itself has no library dependencies.
      env = androidsdk: rec {
        ANDROID_HOME = "${androidsdk}/libexec/android-sdk";
        ANDROID_JAR = "${ANDROID_HOME}/platforms/android-${platform}/android.jar";
        BUILD_TOOLS = "${ANDROID_HOME}/build-tools/${buildTools}";
        KOTLIN_LIB = "${pkgs.kotlin}/lib";
      };
      tools = [
        pkgs.kotlin
        pkgs.jdk21_headless
        pkgs.zip
        pkgs.unzip
      ];

      shell = androidsdk: pkgs.mkShell (env androidsdk // {
        packages = tools ++ [ androidsdk pkgs.python3 ];
      });
    in
    {
      packages.${system}.default = pkgs.stdenv.mkDerivation (env (sdk { }) // {
        pname = "waypoint";
        version = pkgs.lib.fileContents ./VERSION;
        src = self;
        nativeBuildInputs = tools;
        # Unsigned: the signing key never enters the Nix store. `./build.sh sign` adds it.
        buildPhase = "export HOME=$TMPDIR; bash build.sh test apk";
        installPhase = "install -D out/waypoint-unsigned.apk -t $out";
        dontFixup = true;
      });

      devShells.${system} = {
        default = shell (sdk { });
        emulator = shell (sdk {
          # The oldest supported, the one before the target, and the target.
          platformVersions = [ "29" "34" platform ];
          includeEmulator = true;
          includeSystemImages = true;
          systemImageTypes = [ "google_apis" ];
          abiVersions = [ "x86_64" ];
        });
      };
    };
}
