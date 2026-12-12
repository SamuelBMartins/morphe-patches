import { execFile } from 'node:child_process';
import { promisify } from 'node:util';

const exec = promisify(execFile);

// The previous plugin imports semantic-release internals removed in v26.
// Merge main into dev using checkout's persisted Git credentials, preserving dev commits.
export async function success({ source, target }, { branch, nextRelease, cwd, env, logger }) {
  if (branch.name !== source) return;
  const git = (...args) => exec('git', args, { cwd, env });
  logger.log(`Merging ${nextRelease.gitTag} into ${target}`);
  await git('fetch', 'origin', source, target);
  await git('stash', 'push', '-m', 'Release workspace before backmerge');
  await git('checkout', '-B', target, `origin/${target}`);
  await git('merge', '--no-edit', nextRelease.gitTag);
  await git('push', 'origin', `HEAD:${target}`);
}
