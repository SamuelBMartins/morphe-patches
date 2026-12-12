import { appendFile } from 'node:fs/promises';
import semanticRelease from 'semantic-release';

// Run under setup-node's Node 26 rather than an action's bundled Node runtime.
const result = await semanticRelease();
if (process.env.GITHUB_OUTPUT) {
  await appendFile(process.env.GITHUB_OUTPUT,
    `new_release_published=${Boolean(result)}\n` +
    (result ? `new_release_git_tag=${result.nextRelease.gitTag}\n` : ''));
}
