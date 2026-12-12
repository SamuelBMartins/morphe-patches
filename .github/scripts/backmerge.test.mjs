import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { mkdtemp, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import test from 'node:test';
import { success } from './backmerge.mjs';

test('prereleases leave dev alone', async () => {
  await success({ source: 'main', target: 'dev' }, { branch: { name: 'dev' } });
});

test('stable release merges and pushes dev while preserving its commits', async () => {
  const dir = await mkdtemp(join(tmpdir(), 'smarty-backmerge-'));
  const repo = join(dir, 'checkout');
  const remote = join(dir, 'remote.git');
  const git = (cwd, ...args) => execFileSync('git', args, { cwd, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] }).trim();
  try {
    git(dir, 'init', '--bare', remote);
    git(dir, 'clone', remote, repo);
    git(repo, 'config', 'user.name', 'Release test');
    git(repo, 'config', 'user.email', 'release@example.invalid');
    git(repo, 'config', 'commit.gpgsign', 'false');
    git(repo, 'checkout', '-b', 'main');
    await writeFile(join(repo, 'base'), 'base');
    git(repo, 'add', '.');
    git(repo, 'commit', '-m', 'initial');
    git(repo, 'push', 'origin', 'main');
    git(repo, 'checkout', '-b', 'dev');
    await writeFile(join(repo, 'development'), 'development');
    git(repo, 'add', '.');
    git(repo, 'commit', '-m', 'feat: development');
    git(repo, 'push', 'origin', 'dev');
    git(repo, 'checkout', 'main');
    await writeFile(join(repo, 'stable'), 'release');
    git(repo, 'add', '.');
    git(repo, 'commit', '-m', 'fix: stable release');
    git(repo, 'tag', 'v1.0.0');
    git(repo, 'push', 'origin', 'main', '--tags');
    await writeFile(join(repo, 'base'), 'uncommitted build changes');
    await success({ source: 'main', target: 'dev' }, {
      branch: { name: 'main' }, nextRelease: { gitTag: 'v1.0.0' },
      cwd: repo, env: process.env, logger: { log() {} },
    });
    git(repo, 'merge-base', '--is-ancestor', 'v1.0.0', 'origin/dev');
    assert.equal(git(remote, 'show', 'dev:development'), 'development');
    assert.equal(git(remote, 'show', 'dev:stable'), 'release');
    assert.match(git(repo, 'stash', 'show', '-p'), /uncommitted build changes/);
  } finally {
    await rm(dir, { recursive: true, force: true });
  }
});
