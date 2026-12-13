# Java Execution Security

Java submissions are executed locally with `ProcessBuilder` in a temporary
workspace. Compilation and program execution use separate processes and
per-process time limits. Workspace files are removed after evaluation.

This implementation is an isolated execution pipeline, but it is **not a
security sandbox**. Local ProcessBuilder execution does not prevent a
candidate program from attempting access to the operating system,
environment variables, local files, network resources, or host processes,
subject to the permissions of the server process.

Deploy the platform with a dedicated low-privilege operating-system account,
a restricted filesystem and network environment, container or virtual-machine
isolation, resource limits, and host-level monitoring for production use.

DSA questions declare either `STDIN` or `METHOD` execution. `METHOD` questions
store the required class, method, parameter types, and return type; test inputs
are JSON arrays of typed arguments and a generated harness invokes the candidate
method once per case. Only public test-case details are returned to the client.
Both execution formats use the same local compiler, timeout, output limit, and
temporary-workspace cleanup pipeline.
