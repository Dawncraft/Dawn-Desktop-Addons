package io.github.dawncraft.desktopaddons.wallpaper.script

internal object PresetScripts {
    val stillLife = """
        let angleY = 0;
        let velocity = 0;
        let dragging = false;

        function onTouch(action, nx, ny, dx, dy) {
            if (action === 'down') {
                dragging = true;
                velocity = 0;
            } else if (action === 'move') {
                const delta = dx * 180;
                velocity = velocity * 0.7 + delta * 0.3;
                angleY = (angleY + delta) % 360;
                scene.setItemRotation('item_still_life_3d', 0, angleY, 0);
            } else if (action === 'up' || action === 'cancel') {
                dragging = false;
            }
        }

        function onUpdate(dt) {
            if (!dragging && Math.abs(velocity) > 0.02) {
                angleY = (angleY + velocity * dt * 36) % 360;
                velocity *= Math.pow(0.08, dt);
                scene.setItemRotation('item_still_life_3d', 0, angleY, 0);
            }
        }

    """.trimIndent()

    val goodMorning = """
        const ITEM = 'item_good_morning';
        let wordsState = 'shown';
        let wordsTimer = 0;
        let rainActive = false;
        let rainTimer = 0;
        let manualRain = false;
        let lastTapTime = -1;

        function onResize(width, height) {
            const aspect = width / height;
            const scale = Math.min(1, 1 / aspect);
            const x = -Math.min(0.43 - 0.08 * scale, aspect * 0.55);
            const y = Math.min(0.365, 0.28 / aspect);
            scene.setNodeTransform(ITEM, 'word_zao', x, y, 0.08, 0, 0, 0, scale);
            scene.setNodeTransform(ITEM, 'word_an', x + 0.035 * scale, y - 0.134 * scale, 0.08, 0, 0, 0, scale);
            scene.setNodeTransform(ITEM, 'word_dot', x + 0.0925 * scale, y - 0.1625 * scale, 0.08, 0, 0, 0, scale);
        }

        function setWordsAlpha(a0, a1, a2) {
            scene.setNodeOpacity(ITEM, 'word_zao', a0);
            scene.setNodeOpacity(ITEM, 'word_an', a1);
            scene.setNodeOpacity(ITEM, 'word_dot', a2);
        }

        function onTouch(action, nx, ny) {
            if (action !== 'down') return;
            if (wordsState === 'shown' && nx >= -0.95 && nx <= 0.05 && ny >= 0.0 && ny <= 0.78) {
                wordsState = 'hiding';
                wordsTimer = 0;
                scene.log('words hide');
                return;
            }
            if (nx > 0.45 && ny < -0.45) {
                const now = Date.now();
                if (lastTapTime > 0 && now - lastTapTime < 450) {
                    manualRain = !manualRain;
                    rainActive = manualRain;
                    scene.playAnimation(ITEM, rainActive ? 1 : 0, true);
                    scene.log(rainActive ? 'rain on' : 'rain off');
                    lastTapTime = -1;
                } else {
                    lastTapTime = now;
                }
            }
        }

        function onUpdate(dt, time) {
            const twiAlpha = 0.25 + 0.75 * (0.5 + 0.5 * Math.sin(time.elapsed * Math.PI * 0.5));
            scene.setNodeOpacity(ITEM, 'twilight', twiAlpha);

            if (wordsState === 'hiding') {
                wordsTimer += dt;
                const a0 = Math.max(0, 1 - wordsTimer / 1.2);
                const a1 = Math.max(0, 1 - Math.max(0, wordsTimer - 0.35) / 1.2);
                const a2 = Math.max(0, 1 - Math.max(0, wordsTimer - 0.7) / 1.2);
                setWordsAlpha(a0, a1, a2);
                if (wordsTimer >= 2.0) {
                    wordsState = 'waiting';
                    wordsTimer = 0;
                }
            } else if (wordsState === 'waiting') {
                wordsTimer += dt;
                if (wordsTimer >= 3.0) {
                    wordsState = 'showing';
                    wordsTimer = 0;
                }
            } else if (wordsState === 'showing') {
                wordsTimer += dt;
                const a0 = Math.min(1, wordsTimer / 1.2);
                const a1 = Math.min(1, Math.max(0, wordsTimer - 0.35) / 1.2);
                const a2 = Math.min(1, Math.max(0, wordsTimer - 0.7) / 1.2);
                setWordsAlpha(a0, a1, a2);
                if (wordsTimer >= 2.0) {
                    wordsState = 'shown';
                    setWordsAlpha(1, 1, 1);
                }
            }

            if (!manualRain) {
                if (!rainActive && time.minute === 0) {
                    rainActive = true;
                    rainTimer = 0;
                    scene.playAnimation(ITEM, 1, true);
                } else if (rainActive) {
                    rainTimer += dt;
                    if (rainTimer >= 180) {
                        rainActive = false;
                        scene.playAnimation(ITEM, 0, true);
                    }
                }
            }
        }

    """.trimIndent()

    val phaseBeam = """
        const ITEM = 'item_phase_beam';
        const HALF_W = 0.62;
        const HALF_H = 1.12;
        const SIZE_UNIT = 0.0175;
        const COUNT = 28;

        let targetScroll = 0.5;
        let curScroll = 0.5;
        const dots = [];
        const beams = [];

        function rand(min, max) {
            return min + Math.random() * (max - min);
        }

        for (let i = 0; i < COUNT; i++) {
            let z;
            if (i < 3) z = 14.0;
            else if (i < 7) z = 25.0;
            else if (i === 10) z = 24.0;
            else z = rand(6.0, 14.0);
            dots.push({
                x: i === 10 ? 1.0 : rand(0.0, 3.0),
                y: rand(-1.25, 1.25),
                z: z,
            });

            const bz = i < 20 ? rand(4.0, 10.0) / 2.0 : rand(4.0, 35.0) / 2.0;
            beams.push({
                x: rand(-1.25, 1.25),
                y: rand(-1.05, 1.205),
                z: bz,
            });
        }

        function applyAll() {
            const newOffset = curScroll * 2.0;
            const bgX = -((curScroll - 0.5) / 7.0) * HALF_W;
            scene.setNodeTransform(ITEM, 'bg', bgX, 0, -0.10, 0, 0, 0, 1);

            for (let i = 0; i < COUNT; i++) {
                const b = beams[i];
                const bsx = b.x - newOffset * (b.z * 7.0) / 100.0;
                scene.setNodeTransform(ITEM, 'beam_' + i, bsx * HALF_W, b.y * HALF_H, 0.00 + i * 0.001, 0, 0, 0, b.z * SIZE_UNIT);

                const d = dots[i];
                const dsx = d.x - newOffset * (d.z * 7.0) / 100.0;
                scene.setNodeTransform(ITEM, 'dot_' + i, dsx * HALF_W, d.y * HALF_H, 0.04 + i * 0.001, 0, 0, 0, d.z * SIZE_UNIT);
            }
        }

        function onInit() {
            applyAll();
        }

        function onScroll(xOffset) {
            targetScroll = Math.max(0, Math.min(1, xOffset));
        }

        function onUpdate(dt) {
            curScroll += (targetScroll - curScroll) * Math.min(1, dt * 10);
            const step = dt * 15.15;
            for (let i = 0; i < COUNT; i++) {
                const b = beams[i];
                if (b.x / b.z > 0.5) b.x = -1.0;
                if (b.y > 1.05) {
                    b.y = -1.05;
                    b.x = rand(-1.25, 1.25);
                } else {
                    b.y += 0.00016 * b.z * step;
                }
                b.x += 0.0001 * b.z * step;

                const d = dots[i];
                if (d.x / d.z > 0.5) d.x = -1.0;
                if (d.y > 1.25) {
                    d.y = -1.25;
                    d.x = rand(0.0, 3.0);
                } else {
                    d.y += 0.00022 * d.z * step;
                }
                d.x += 0.000156 * d.z * step;
            }
            applyAll();
        }

    """.trimIndent()
}
