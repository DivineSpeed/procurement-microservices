import { defineConfig } from 'vitest/config';

/**
 * Vitest settings for `ng test` (angular.json: test.options.runnerConfig). The Angular CLI builds its own Vitest
 * project (test files, jsdom, setup) and merges this file's "test" section into it.
 *
 * #71: the first component test of each file compiles Angular Material's components in jsdom. In the Docker image
 * build, with the whole application stack running on the same CPUs, that took 5.9-6.2 s, over Vitest's default 5 s
 * timeout (4 first tests failed, all the others passed, one file unchanged since Phase 1). 30 s leaves room on a busy
 * machine and in CI (Jenkins, Phase 9); a test that really hangs still fails.
 */
export default defineConfig({
  test: {
    testTimeout: 30000,
    hookTimeout: 30000,
  },
});
