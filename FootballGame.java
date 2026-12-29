import java.awt.*;
import java.awt.event.*;
import java.util.Random;
import javax.sound.sampled.*;
import javax.swing.*;

public class FootballGame extends JPanel implements ActionListener {

    final int W = 1180, H = 760;
    final int L = 110, R = 1070, T = 118, B = 655;
    final int TEAM_SIZE = 11;

    Timer timer = new Timer(16, this);
    Random random = new Random();
    SoundEngine sound = new SoundEngine();

    class Player {
        double x, y, homeX, homeY;
        double vx, vy, facing = 0;
        double roamX = 0, roamY = 0;
        int roamTimer = 0;
        int number;
        boolean blue;
        double animation = 0;
        double kickAnim = 0;
        int cooldown = 0;
        int holdTicks = 0;

        Player(double x, double y, int number, boolean blue) {
            this.x = x;
            this.y = y;
            homeX = x;
            homeY = y;
            this.number = number;
            this.blue = blue;
            this.roamTimer = 15 + random.nextInt(55);
        }
    }

    Player[] blue = new Player[TEAM_SIZE];
    Player[] red = new Player[TEAM_SIZE];

    Player selected;
    Player ballOwner;
    Player lastKicker;

    double ballX = 590, ballY = 386, ballZ = 0;
    double ballVX, ballVY, ballVZ;
    double ballSpin = 0;

    int selectedIndex = 8;
    int blueScore = 0, redScore = 0;
    int blueShots = 0, redShots = 0;
    int bluePasses = 0, redPasses = 0;
    int bluePossTicks = 0, redPossTicks = 0;
    int seconds = 180;
    int ticks = 0;
    int goalFlash = 0;
    int saveFlash = 0;
    int passCooldown = 0;

    boolean up, down, left, right;
    boolean gameOver = false;

    public FootballGame() {
        setPreferredSize(new Dimension(W, H));
        setBackground(new Color(14, 17, 23));
        setFocusable(true);

        createPlayers();
        selected = blue[selectedIndex];
        setupControls();

        sound.whistle(true);
        timer.start();
    }

    void createPlayers() {
        double[][] b = {
            {L + 36, 386},
            {L + 135, 185}, {L + 125, 315}, {L + 125, 457}, {L + 135, 587},
            {L + 310, 230}, {L + 300, 386}, {L + 310, 542},
            {L + 465, 240}, {L + 485, 386}, {L + 465, 532}
        };

        double[][] r = {
            {R - 36, 386},
            {R - 135, 185}, {R - 125, 315}, {R - 125, 457}, {R - 135, 587},
            {R - 310, 230}, {R - 300, 386}, {R - 310, 542},
            {R - 465, 240}, {R - 485, 386}, {R - 465, 532}
        };

        for (int i = 0; i < TEAM_SIZE; i++) {
            blue[i] = new Player(b[i][0], b[i][1], i + 1, true);
            red[i] = new Player(r[i][0], r[i][1], i + 1, false);
        }
    }

    void setupControls() {
        bind("pressed W", () -> up = true);
        bind("released W", () -> up = false);
        bind("pressed S", () -> down = true);
        bind("released S", () -> down = false);
        bind("pressed A", () -> left = true);
        bind("released A", () -> left = false);
        bind("pressed D", () -> right = true);
        bind("released D", () -> right = false);

        // Single cycle switch across all 11 players.
        bind("TAB", this::switchPlayer);

        // Direct player-to-player switch keys 1-9 (players #1-#9) and 0 (player #10).
        String[] switchKeys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};
        for (int i = 0; i < switchKeys.length; i++) {
            final int idx = i;
            bind(switchKeys[i], () -> selectPlayerIndex(idx));
        }

        // Q passes the ball from the selected player to a teammate.
        bind("Q", this::passPlayerToPlayer);

        bind("SPACE", this::shoot);
        bind("R", this::restart);
    }

    void bind(String key, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    double distance(double x1, double y1, double x2, double y2) {
        return Math.hypot(x2 - x1, y2 - y1);
    }

    void selectPlayer(Player target) {
        for (int i = 0; i < TEAM_SIZE; i++) {
            if (blue[i] == target) {
                selectedIndex = i;
                selected = target;
                return;
            }
        }
    }

    void selectPlayerIndex(int idx) {
        if (idx >= 0 && idx < TEAM_SIZE) {
            selectedIndex = idx;
            selected = blue[idx];
        }
    }

    void switchPlayer() {
        selectedIndex = (selectedIndex + 1) % TEAM_SIZE;
        selected = blue[selectedIndex];
    }

    boolean canKick(Player p) {
        return p.cooldown == 0
                && (ballOwner == p || (distance(p.x, p.y, ballX, ballY) < 34 && ballZ < 24));
    }

    void launchBall(Player kicker, double tx, double ty, double speed, double lift, boolean isShot) {
        double dx = tx - ballX;
        double dy = ty - ballY;
        double d = Math.max(1.0, Math.hypot(dx, dy));

        kicker.facing = Math.atan2(dy, dx);
        kicker.kickAnim = 1.0;
        kicker.cooldown = 16;
        kicker.holdTicks = 0;

        ballOwner = null;
        lastKicker = kicker;
        ballX = kicker.x + Math.cos(kicker.facing) * 18;
        ballY = kicker.y + Math.sin(kicker.facing) * 18;
        ballVX = (dx / d) * speed;
        ballVY = (dy / d) * speed;
        ballVZ = lift;
        ballSpin += (random.nextBoolean() ? 1 : -1) * 0.45;

        if (isShot) {
            if (kicker.blue) blueShots++; else redShots++;
            sound.kick(true);
        } else {
            if (kicker.blue) bluePasses++; else redPasses++;
            passCooldown = 34;
            sound.kick(false);
        }
    }

    void shoot() {
        if (gameOver || !canKick(selected)) return;
        double targetY = 386 + (random.nextDouble() - 0.5) * 90;
        launchBall(selected, R + 12, targetY, 14.2, 5.2, true);
    }

    void passPlayerToPlayer() {
        if (gameOver || !canKick(selected)) return;

        Player target = findBestPassTarget(blue, selected, true);
        if (target != null) {
            launchBall(selected, target.x + target.vx * 8, target.y + target.vy * 8, 10.6, 1.4, false);
        }
    }

    Player findBestPassTarget(Player[] team, Player passer, boolean isBlue) {
        Player best = null;
        double bestScore = Double.MAX_VALUE;

        for (int i = 1; i < TEAM_SIZE; i++) {
            Player mate = team[i];
            if (mate == passer) continue;

            double dist = distance(passer.x, passer.y, mate.x, mate.y);
            if (dist < 85 || dist > 520) continue;

            double pressure = 0;
            Player[] opponents = isBlue ? red : blue;
            for (Player opp : opponents) {
                double od = distance(opp.x, opp.y, mate.x, mate.y);
                if (od < 42) pressure += (42 - od) * 3.0;
            }

            double directionBonus = isBlue
                    ? (mate.x > passer.x - 40 ? -45 : 45)
                    : (mate.x < passer.x + 40 ? -45 : 45);
            double score = dist + pressure + directionBonus;
            if (score < bestScore) {
                bestScore = score;
                best = mate;
            }
        }
        return best;
    }

    void updateRoam(Player p) {
        p.roamTimer--;
        if (p.roamTimer <= 0) {
            p.roamTimer = 38 + random.nextInt(70);
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = 25 + random.nextDouble() * 75;
            p.roamX = Math.cos(angle) * radius;
            p.roamY = Math.sin(angle) * radius;
        }
    }

    Player findClosestOutfielder(Player[] team) {
        Player closest = team[1];
        double minDist = Double.MAX_VALUE;
        for (int i = 1; i < TEAM_SIZE; i++) {
            double d = distance(team[i].x, team[i].y, ballX, ballY);
            if (d < minDist) {
                minDist = d;
                closest = team[i];
            }
        }
        return closest;
    }

    void movePlayer(Player p, double tx, double ty, double speed) {
        double dx = tx - p.x;
        double dy = ty - p.y;
        double d = Math.hypot(dx, dy);

        if (d > 4) {
            double step = Math.min(speed, d);
            p.vx = (dx / d) * step;
            p.vy = (dy / d) * step;
            p.x += p.vx;
            p.y += p.vy;
            p.facing = Math.atan2(p.vy, p.vx);
            p.animation += 0.24;
        } else {
            p.vx *= 0.7;
            p.vy *= 0.7;
        }

        if (p.kickAnim > 0) p.kickAnim = Math.max(0, p.kickAnim - 0.09);
        if (p.cooldown > 0) p.cooldown--;
        keepInside(p);
    }

    void keepInside(Player p) {
        p.x = Math.max(L + 14, Math.min(R - 14, p.x));
        p.y = Math.max(T + 14, Math.min(B - 14, p.y));
    }

    void updateControlledPlayer() {
        double dx = 0, dy = 0;
        if (up) dy--;
        if (down) dy++;
        if (left) dx--;
        if (right) dx++;

        if (dx != 0 || dy != 0) {
            double d = Math.hypot(dx, dy);
            selected.vx = (dx / d) * 4.4;
            selected.vy = (dy / d) * 4.4;
            selected.x += selected.vx;
            selected.y += selected.vy;
            selected.facing = Math.atan2(dy, dx);
            selected.animation += 0.32;
            keepInside(selected);
        } else {
            selected.vx *= 0.75;
            selected.vy *= 0.75;
        }

        if (selected.kickAnim > 0) selected.kickAnim = Math.max(0, selected.kickAnim - 0.09);
        if (selected.cooldown > 0) selected.cooldown--;
    }

    void updateTeammates() {
        Player chaser = findClosestOutfielder(blue);
        boolean blueHasBall = ballOwner != null && ballOwner.blue;

        if (ballOwner == blue[0] && blue[0].cooldown == 0) {
            blue[0].holdTicks++;
            if (blue[0].holdTicks > 26) {
                Player mate = findBestPassTarget(blue, blue[0], true);
                if (mate == null) mate = blue[5];
                launchBall(blue[0], mate.x + mate.vx * 8, mate.y + mate.vy * 8, 10.6, 2.0, false);
                selectPlayer(mate);
            }
        }

        for (int i = 0; i < TEAM_SIZE; i++) {
            Player p = blue[i];
            updateRoam(p);
            if (p == selected) continue;

            double tx = p.homeX + p.roamX;
            double ty = p.homeY + p.roamY;

            if (i == 0) {
                tx = L + 34;
                ty = Math.max(334, Math.min(438, ballY + p.roamY * 0.2));
            } else if (ballOwner == p) {
                p.holdTicks++;
                if (distance(p.x, p.y, R - 55, 386) < 200 && p.cooldown == 0 && p.holdTicks > 14) {
                    launchBall(p, R + 12, 386 + (random.nextDouble() - 0.5) * 84, 13.2, 4.2, true);
                    continue;
                }
                if (p.cooldown == 0 && (p.holdTicks > 48 || (ticks % 32 == 0 && random.nextDouble() < 0.35))) {
                    Player mate = findBestPassTarget(blue, p, true);
                    if (mate != null) {
                        launchBall(p, mate.x + mate.vx * 8, mate.y + mate.vy * 8, 10.2, 1.4, false);
                        continue;
                    }
                }
                tx = Math.min(R - 115, p.x + 70);
                ty = 386 + Math.sin(ticks * 0.05 + i) * 55;
            } else if (!blueHasBall && p == chaser) {
                tx = ballX;
                ty = ballY;
            } else if (blueHasBall) {
                tx += 55;
            }

            movePlayer(p, tx, ty, i == 0 ? 2.6 : 2.35);
        }
    }

    void updateOpponents() {
        Player chaser = findClosestOutfielder(red);
        boolean redHasBall = ballOwner != null && !ballOwner.blue;

        if (ballOwner == red[0] && red[0].cooldown == 0) {
            red[0].holdTicks++;
            if (red[0].holdTicks > 28) {
                Player mate = findBestPassTarget(red, red[0], false);
                if (mate == null) mate = red[5];
                launchBall(red[0], mate.x + mate.vx * 8, mate.y + mate.vy * 8, 10.5, 2.2, false);
            }
        }

        for (int i = 0; i < TEAM_SIZE; i++) {
            Player p = red[i];
            updateRoam(p);

            double tx = p.homeX + p.roamX;
            double ty = p.homeY + p.roamY;

            if (i == 0) {
                tx = R - 34;
                ty = Math.max(334, Math.min(438, ballY + p.roamY * 0.2));
            } else if (ballOwner == p) {
                p.holdTicks++;

                if (distance(p.x, p.y, L + 55, 386) < 195 && p.cooldown == 0 && p.holdTicks > 12) {
                    double targetY = 386 + (random.nextDouble() - 0.5) * 84;
                    launchBall(p, L - 12, targetY, 12.6, 3.8, true);
                    continue;
                }

                boolean pressured = distance(p.x, p.y, selected.x, selected.y) < 62;
                if (p.cooldown == 0 && (pressured || p.holdTicks > 40 || (ticks % 26 == 0 && random.nextDouble() < 0.45))) {
                    Player mate = findBestPassTarget(red, p, false);
                    if (mate != null) {
                        launchBall(p, mate.x + mate.vx * 8, mate.y + mate.vy * 8, 9.8, 1.4, false);
                        continue;
                    }
                }

                tx = Math.max(L + 115, p.x - 75);
                ty = 386 + Math.sin(ticks * 0.05 + i) * 52;
            } else if (!redHasBall && p == chaser) {
                tx = ballX;
                ty = ballY;
            } else if (redHasBall) {
                tx -= 55;
            }

            movePlayer(p, tx, ty, i == 0 ? 2.6 : 2.35);
        }
    }

    boolean tryGoalkeeperAutoStop(Player gk, boolean isBlue) {
        if (gk.cooldown > 0) return false;
        boolean inBox = isBlue
                ? (ballX < L + 150 && ballY > 270 && ballY < 502)
                : (ballX > R - 150 && ballY > 270 && ballY < 502);
        if (!inBox) return false;

        if (distance(gk.x, gk.y, ballX, ballY) < 34 && ballZ < 44) {
            ballOwner = gk;
            gk.holdTicks = 0;
            ballVX = ballVY = ballVZ = 0;
            gk.cooldown = 22;
            saveFlash = 24;
            sound.save();
            return true;
        }
        return false;
    }

    void updateBall() {
        if (passCooldown > 0) passCooldown--;

        if (ballOwner != null) {
            if (ballOwner.blue) bluePossTicks++; else redPossTicks++;
            ballX = ballOwner.x + Math.cos(ballOwner.facing) * 18;
            ballY = ballOwner.y + Math.sin(ballOwner.facing) * 18;
            ballZ = 0;
            ballVX = ballVY = ballVZ = 0;
            ballSpin += 0.18;
            return;
        }

        ballX += ballVX;
        ballY += ballVY;

        ballZ += ballVZ;
        ballVZ -= 0.42;
        if (ballZ < 0) {
            ballZ = 0;
            if (Math.abs(ballVZ) > 1.2) {
                ballVZ = -ballVZ * 0.52;
                sound.bounce();
            } else {
                ballVZ = 0;
            }
        }

        double friction = ballZ > 2 ? 0.992 : 0.982;
        ballVX *= friction;
        ballVY *= friction;
        ballSpin += Math.hypot(ballVX, ballVY) * 0.04;

        if (Math.hypot(ballVX, ballVY) < 0.14) {
            ballVX = ballVY = 0;
        }

        if (ballY < T + 10 || ballY > B - 10) {
            ballVY *= -0.78;
            ballY = Math.max(T + 10, Math.min(B - 10, ballY));
            sound.bounce();
        }

        if (tryGoalkeeperAutoStop(blue[0], true) || tryGoalkeeperAutoStop(red[0], false)) {
            return;
        }

        if (ballZ < 18 && Math.hypot(ballVX, ballVY) < 7.6) {
            for (int i = 1; i < TEAM_SIZE; i++) {
                Player p = blue[i];
                if (p.cooldown == 0 && distance(p.x, p.y, ballX, ballY) < 22) {
                    ballOwner = p;
                    p.holdTicks = 0;
                    if (passCooldown > 0 && lastKicker != null && lastKicker.blue && p != lastKicker) {
                        selectPlayer(p);
                    }
                    return;
                }
            }
            for (int i = 1; i < TEAM_SIZE; i++) {
                Player p = red[i];
                if (p.cooldown == 0 && distance(p.x, p.y, ballX, ballY) < 22) {
                    ballOwner = p;
                    p.holdTicks = 0;
                    return;
                }
            }
        }

        if (ballX < L - 12) {
            if (ballY > 336 && ballY < 436) {
                redScore++;
                goalFlash = 45;
                sound.goal();
                resetPositions();
            } else {
                ballX = L;
                ballVX = Math.abs(ballVX) * 0.78;
                sound.bounce();
            }
        }

        if (ballX > R + 12) {
            if (ballY > 336 && ballY < 436) {
                blueScore++;
                goalFlash = 45;
                sound.goal();
                resetPositions();
            } else {
                ballX = R;
                ballVX = -Math.abs(ballVX) * 0.78;
                sound.bounce();
            }
        }
    }

    void resetPositions() {
        ballX = (L + R) / 2.0;
        ballY = (T + B) / 2.0;
        ballZ = 0;
        ballVX = ballVY = ballVZ = 0;
        ballOwner = null;
        lastKicker = null;

        for (Player p : blue) {
            p.x = p.homeX;
            p.y = p.homeY;
            p.vx = p.vy = 0;
            p.roamX = p.roamY = 0;
            p.kickAnim = 0;
            p.holdTicks = 0;
        }
        for (Player p : red) {
            p.x = p.homeX;
            p.y = p.homeY;
            p.vx = p.vy = 0;
            p.roamX = p.roamY = 0;
            p.kickAnim = 0;
            p.holdTicks = 0;
        }
    }

    void restart() {
        blueScore = redScore = 0;
        blueShots = redShots = 0;
        bluePasses = redPasses = 0;
        bluePossTicks = redPossTicks = 0;
        seconds = 180;
        ticks = goalFlash = saveFlash = 0;
        gameOver = false;
        resetPositions();
        sound.whistle(true);
        timer.start();
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (!gameOver) {
            ticks++;
            if (ticks % 63 == 0 && seconds > 0) seconds--;
            if (goalFlash > 0) goalFlash--;
            if (saveFlash > 0) saveFlash--;

            updateControlledPlayer();
            updateTeammates();
            updateOpponents();
            updateBall();

            if (seconds <= 0) {
                gameOver = true;
                sound.whistle(false);
                timer.stop();
            }
        }
        repaint();
    }

    void drawField(Graphics2D g) {
        g.setColor(new Color(16, 19, 26));
        g.fillRect(0, 0, W, H);

        g.setColor(new Color(52, 56, 70));
        g.fillRoundRect(L - 30, 32, (R - L) + 60, 56, 15, 15);
        g.fillRoundRect(L - 30, B + 16, (R - L) + 60, 42, 15, 15);

        Random crowd = new Random(10);
        for (int i = 0; i < 460; i++) {
            int x = (L - 25) + crowd.nextInt((R - L) + 50);
            int baseY = i < 230 ? 40 + crowd.nextInt(38) : (B + 22) + crowd.nextInt(26);
            int wave = (int) (Math.sin(ticks * 0.14 + x * 0.03) * (goalFlash > 0 ? 5 : 1.5));
            g.setColor(new Color(110 + crowd.nextInt(125), 110 + crowd.nextInt(125), 120 + crowd.nextInt(120)));
            g.fillOval(x, baseY + wave, 3, 3);
        }

        int pitchW = R - L;
        int pitchH = B - T;
        g.setColor(new Color(34, 122, 56));
        g.fillRect(L, T, pitchW, pitchH);
        int stripeW = pitchW / 10;
        for (int i = 0; i < 10; i++) {
            if (i % 2 == 0) {
                g.setColor(new Color(44, 138, 64));
                g.fillRect(L + i * stripeW, T, stripeW, pitchH);
            }
        }

        int midX = (L + R) / 2;
        int midY = (T + B) / 2;
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(3));
        g.drawRect(L, T, pitchW, pitchH);
        g.drawLine(midX, T, midX, B);
        g.drawOval(midX - 70, midY - 70, 140, 140);
        g.fillOval(midX - 5, midY - 5, 10, 10);

        g.drawRect(L, 270, 145, 232);
        g.drawRect(R - 145, 270, 145, 232);
        g.drawRect(L, 336, 58, 100);
        g.drawRect(R - 58, 336, 58, 100);

        g.setColor(new Color(235, 240, 245, 210));
        g.fillRect(L - 36, 336, 36, 100);
        g.fillRect(R, 336, 36, 100);
        g.setColor(new Color(120, 125, 135));
        for (int y = 344; y < 436; y += 8) {
            g.drawLine(L - 36, y, L, y);
            g.drawLine(R, y, R + 36, y);
        }
        g.setStroke(new BasicStroke(2));
        g.drawRect(L - 36, 336, 36, 100);
        g.drawRect(R, 336, 36, 100);
    }

    void drawPlayer(Graphics2D original, Player p, boolean isSelected, boolean isGK) {
        Graphics2D g = (Graphics2D) original.create();
        g.translate(p.x, p.y);

        g.setColor(new Color(0, 0, 0, 95));
        g.fillOval(-15, 9, 32, 14);

        double swing = Math.sin(p.animation) * 5;
        double kickReach = Math.sin(p.kickAnim * Math.PI) * 10;
        g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(28, 30, 36));
        g.drawLine(-4, 5, -6 + (int) swing, 14);
        g.drawLine(4, 5, 6 - (int) swing + (int) (Math.cos(p.facing) * kickReach), 14 + (int) (Math.sin(p.facing) * kickReach * 0.5));

        g.rotate(p.facing + Math.PI / 2);

        Color jersey = isGK
                ? (p.blue ? new Color(35, 200, 140) : new Color(245, 185, 35))
                : (p.blue ? new Color(28, 105, 245) : new Color(218, 42, 48));

        g.setColor(new Color(225, 175, 135));
        g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(-9, -3, -15, 4);
        g.drawLine(9, -3, 15, 4);

        g.setPaint(new GradientPaint(-10, -9, jersey.brighter(), 10, 13, jersey.darker()));
        g.fillRoundRect(-10, -9, 20, 22, 7, 7);

        g.setColor(new Color(230, 185, 145));
        g.fillOval(-6, -20, 12, 12);
        g.setColor(new Color(45, 30, 20));
        g.fillArc(-6, -21, 12, 10, 0, 180);

        g.rotate(-(p.facing + Math.PI / 2));

        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 9));
        g.drawString(String.valueOf(p.number), -3, 3);

        if (isSelected) {
            g.setColor(new Color(255, 225, 45));
            g.setStroke(new BasicStroke(2.2f));
            g.drawOval(-20, -25, 40, 48);
        }

        g.dispose();
    }

    void drawBall(Graphics2D g) {
        int x = (int) ballX;
        int y = (int) ballY;
        double liftScale = 1.0 + Math.min(0.55, ballZ / 65.0);
        int radius = (int) Math.round(8 * liftScale);

        int shadowW = Math.max(7, (int) (18 - ballZ * 0.14));
        int shadowH = Math.max(4, (int) (8 - ballZ * 0.06));
        g.setColor(new Color(0, 0, 0, 95));
        g.fillOval(x - shadowW / 2 + (int) (ballZ * 0.15), y + 7, shadowW, shadowH);

        int drawY = (int) (y - ballZ);
        g.setPaint(new RadialGradientPaint(x - radius * 0.3f, drawY - radius * 0.3f, radius * 1.4f,
                new float[]{0f, 1f}, new Color[]{Color.WHITE, new Color(195, 202, 210)}));
        g.fillOval(x - radius, drawY - radius, radius * 2, radius * 2);

        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.2f));
        g.drawOval(x - radius, drawY - radius, radius * 2, radius * 2);

        int px = (int) (Math.cos(ballSpin) * radius * 0.35);
        int py = (int) (Math.sin(ballSpin) * radius * 0.35);
        g.fillOval(x + px - 2, drawY + py - 2, 5, 5);
    }

    void drawDashboards(Graphics2D g) {
        g.setColor(new Color(10, 15, 25, 240));
        g.fillRoundRect(410, 10, 360, 72, 14, 14);

        g.setFont(new Font("Arial", Font.BOLD, 18));
        g.setColor(new Color(70, 150, 255));
        g.drawString("BLUE FC (11)", 432, 38);

        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 28));
        g.drawString(blueScore + "  -  " + redScore, 556, 48);

        g.setColor(new Color(255, 90, 90));
        g.setFont(new Font("Arial", Font.BOLD, 18));
        g.drawString("RED FC (11)", 652, 38);

        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 15));
        g.drawString(String.format("%02d:%02d", seconds / 60, seconds % 60), 566, 72);

        int totalPoss = Math.max(1, bluePossTicks + redPossTicks);
        int bluePct = (int) Math.round(bluePossTicks * 100.0 / totalPoss);
        int redPct = 100 - bluePct;

        drawSideDashboard(g, 8, T, 90, "BLUE STATS", new Color(70, 150, 255),
                bluePct + "%", blueShots, bluePasses, "#" + selected.number);
        drawSideDashboard(g, W - 98, T, 90, "RED STATS", new Color(255, 90, 90),
                redPct + "%", redShots, redPasses, "ROAM AI");

        double speed = Math.hypot(ballVX, ballVY);
        g.setColor(new Color(12, 17, 28, 235));
        g.fillRoundRect(L - 30, H - 46, (R - L) + 60, 38, 10, 10);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.BOLD, 12));
        g.drawString(
                String.format("WASD Move | 1-0 Switch | TAB Cycle | Q Pass | SPACE Shoot | R Restart | Ball: %.1f m/s  Z:%.0f",
                        speed * 2.2, ballZ),
                L - 12, H - 22);
    }

    void drawSideDashboard(Graphics2D g, int x, int y, int w, String title, Color accent,
                           String poss, int shots, int passes, String tag) {
        g.setColor(new Color(12, 17, 28, 235));
        g.fillRoundRect(x, y, w, 240, 12, 12);
        g.setColor(accent);
        g.setFont(new Font("Arial", Font.BOLD, 11));
        g.drawString(title, x + 12, y + 24);

        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.PLAIN, 11));
        g.drawString("Poss: " + poss, x + 12, y + 60);
        g.drawString("Shots: " + shots, x + 12, y + 95);
        g.drawString("Passes: " + passes, x + 12, y + 130);
        g.drawString("Mode: " + tag, x + 12, y + 165);
        g.drawString("GK Save: ON", x + 12, y + 205);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        drawField(g);

        for (int i = 0; i < TEAM_SIZE; i++) drawPlayer(g, blue[i], blue[i] == selected, i == 0);
        for (int i = 0; i < TEAM_SIZE; i++) drawPlayer(g, red[i], false, i == 0);

        drawBall(g);
        drawDashboards(g);

        if (saveFlash > 0) {
            g.setColor(new Color(90, 235, 190, Math.min(200, saveFlash * 8)));
            g.setFont(new Font("Arial", Font.BOLD, 34));
            g.drawString("GK SAVE!", (L + R) / 2 - 78, 220);
        }

        if (goalFlash > 0) {
            g.setColor(new Color(255, 220, 60, Math.min(200, goalFlash * 4)));
            g.setFont(new Font("Arial", Font.BOLD, 64));
            g.drawString("GOAL!", (L + R) / 2 - 90, (T + B) / 2 + 18);
        }

        if (gameOver) {
            g.setColor(new Color(0, 0, 0, 195));
            g.fillRect(0, 0, W, H);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.BOLD, 45));
            g.drawString("FULL TIME", W / 2 - 125, H / 2 - 45);
            g.setFont(new Font("Arial", Font.BOLD, 25));
            g.drawString("FINAL SCORE: " + blueScore + " - " + redScore, W / 2 - 140, H / 2 + 5);
            g.setFont(new Font("Arial", Font.PLAIN, 18));
            g.drawString("Press R to play again", W / 2 - 92, H / 2 + 55);
        }

        g.dispose();
    }

    static class SoundEngine {
        void kick(boolean power) {
            playTone(power ? 110 : 155, power ? 120 : 80, 0.55);
        }

        void save() {
            playTone(320, 90, 0.45);
        }

        void bounce() {
            playTone(210, 45, 0.25);
        }

        void whistle(boolean kickoff) {
            playTone(kickoff ? 2650 : 2300, kickoff ? 280 : 650, 0.22);
        }

        void goal() {
            new Thread(() -> {
                playTone(523, 140, 0.35);
                sleep(120);
                playTone(659, 140, 0.35);
                sleep(120);
                playTone(784, 340, 0.4);
            }).start();
        }

        void sleep(long ms) {
            try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
        }

        void playTone(double freq, int ms, double volume) {
            new Thread(() -> {
                try {
                    float sampleRate = 22050f;
                    int samples = (int) (sampleRate * ms / 1000.0);
                    byte[] buf = new byte[samples];
                    for (int i = 0; i < samples; i++) {
                        double env = 1.0 - (i / (double) samples);
                        double wave = Math.sin(2.0 * Math.PI * freq * i / sampleRate);
                        buf[i] = (byte) (wave * env * volume * 127.0);
                    }
                    AudioFormat fmt = new AudioFormat(sampleRate, 8, 1, true, false);
                    try (SourceDataLine line = AudioSystem.getSourceDataLine(fmt)) {
                        line.open(fmt);
                        line.start();
                        line.write(buf, 0, buf.length);
                        line.drain();
                    }
                } catch (Exception ignored) {
                }
            }).start();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Ultimate Football Arena 11v11");
            FootballGame game = new FootballGame();
            frame.add(game);
            frame.pack();
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setLocationRelativeTo(null);
            frame.setResizable(false);
            frame.setVisible(true);
            game.requestFocusInWindow();
        });
    }
}