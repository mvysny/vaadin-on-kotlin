# v-herd.app starts the demo with this; its project memory is 400 MB, since the demo needs about
# -Xmx plus 170 MB (R_v_herd). No shell runs the line, so a variable carries one JVM flag at most.
web: env SERVER_PORT=$PORT MALLOC_ARENA_MAX=2 JAVA_OPTS=-Xmx160m vok-example-crud/build/install/vok-example-crud/bin/vok-example-crud
