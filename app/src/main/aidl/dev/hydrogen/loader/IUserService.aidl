package dev.hydrogen.loader;

interface IUserService {
    // reserved by Shizuku for service teardown
    void destroy() = 16777114;

    // runs `sh -c cmd` as shell (uid 2000), returns output + "[exit N]"
    String exec(String cmd) = 1;
}
