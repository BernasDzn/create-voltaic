/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.bernasdzn.voltaic.solver.ac;

/**
 * LU factorisation with partial pivoting for complex matrices stored as separate
 * real and imaginary parts. Same algorithm as {@code LuDecomposition}, in complex
 * arithmetic.
 */
public final class ComplexLu {
    private ComplexLu() {}

    /** Factors {@code (re, im)} in place. Returns false if the matrix is singular. */
    public static boolean factor(double[][] re, double[][] im, int n, int[] ipvt) {
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < j; i++) {
                double qr = re[i][j], qi = im[i][j];
                for (int k = 0; k < i; k++) {
                    qr -= re[i][k] * re[k][j] - im[i][k] * im[k][j];
                    qi -= re[i][k] * im[k][j] + im[i][k] * re[k][j];
                }
                re[i][j] = qr;
                im[i][j] = qi;
            }
            double largest = -1;
            int largestRow = -1;
            for (int i = j; i < n; i++) {
                double qr = re[i][j], qi = im[i][j];
                for (int k = 0; k < j; k++) {
                    qr -= re[i][k] * re[k][j] - im[i][k] * im[k][j];
                    qi -= re[i][k] * im[k][j] + im[i][k] * re[k][j];
                }
                re[i][j] = qr;
                im[i][j] = qi;
                double x = qr * qr + qi * qi;
                if (x > largest) {
                    largest = x;
                    largestRow = i;
                }
            }
            if (largestRow < 0 || !(largest > 0)) {
                return false;
            }
            if (j != largestRow) {
                double[] t = re[largestRow];
                re[largestRow] = re[j];
                re[j] = t;
                t = im[largestRow];
                im[largestRow] = im[j];
                im[j] = t;
            }
            ipvt[j] = largestRow;
            if (j != n - 1) {
                double pr = re[j][j], pi = im[j][j];
                double d = pr * pr + pi * pi;
                double mr = pr / d, mi = -pi / d; // 1 / pivot
                for (int i = j + 1; i < n; i++) {
                    double ar = re[i][j], ai = im[i][j];
                    re[i][j] = ar * mr - ai * mi;
                    im[i][j] = ar * mi + ai * mr;
                }
            }
        }
        return true;
    }

    /** Solves the factored system in place: {@code (bRe, bIm)} becomes the solution. */
    public static void solve(double[][] re, double[][] im, int n, int[] ipvt, double[] bRe, double[] bIm) {
        int bi = -1;
        for (int i = 0; i < n; i++) {
            int row = ipvt[i];
            double sr = bRe[row], si = bIm[row];
            bRe[row] = bRe[i];
            bIm[row] = bIm[i];
            bRe[i] = sr;
            bIm[i] = si;
            if (bi >= 0) {
                for (int j = bi; j < i; j++) {
                    sr -= re[i][j] * bRe[j] - im[i][j] * bIm[j];
                    si -= re[i][j] * bIm[j] + im[i][j] * bRe[j];
                }
                bRe[i] = sr;
                bIm[i] = si;
            } else if (sr != 0 || si != 0) {
                bi = i;
            }
        }
        for (int i = n - 1; i >= 0; i--) {
            double tr = bRe[i], ti = bIm[i];
            for (int j = i + 1; j < n; j++) {
                tr -= re[i][j] * bRe[j] - im[i][j] * bIm[j];
                ti -= re[i][j] * bIm[j] + im[i][j] * bRe[j];
            }
            double pr = re[i][i], pi = im[i][i];
            double d = pr * pr + pi * pi;
            bRe[i] = (tr * pr + ti * pi) / d;
            bIm[i] = (ti * pr - tr * pi) / d;
        }
    }
}
