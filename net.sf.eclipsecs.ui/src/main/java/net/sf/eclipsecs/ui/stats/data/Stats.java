///////////////////////////////////////////////////////////////////////////////////////////////
//
// Copyright (C) 2003-2023  David Schneider, Lars Ködderitzsch, Fabrice Bellingard
//
// This library is free software; you can redistribute it and/or
// modify it under the terms of the GNU Lesser General Public
// License as published by the Free Software Foundation; either
// version 2.1 of the License, or (at your option) any later version.
//
// This library is distributed in the hope that it will be useful,
// but WITHOUT ANY WARRANTY; without even the implied warranty of
// MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
// Lesser General Public License for more details.
//
// You should have received a copy of the GNU Lesser General Public
// License along with this library; if not, write to the Free Software
// Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301  USA
//
///////////////////////////////////////////////////////////////////////////////////////////////

package net.sf.eclipsecs.ui.stats.data;

import java.util.Collection;

/**
 * Classe qui véhicule les statistiques Checkstyle. Elle contient notamment la liste des différentes
 * erreurs avec leur comptage.
 *
 */
public class Stats {

    /** Liste des différentes erreurs. */
    private Collection<MarkerStat> markerStats;

    /**
     * Nombre de marqueurs scannés.
     */
    private int markerCount;

    /** The number of all markers in the workspace. */
    private int workspaceMarkerCount;

    /**
     * Constructeur.
     *
     * @param markerStats
     *            la liste des MarkerStats
     * @param markerCount
     *            le nombre de marqueurs scannés
     * @param workspaceMarkerCount
     *            the number of all checkstyle markers in the workspace
     */
    public Stats(Collection<MarkerStat> markerStats, int markerCount, int workspaceMarkerCount) {
        this.markerStats = markerStats;
        this.markerCount = markerCount;
        this.workspaceMarkerCount = workspaceMarkerCount;
    }

    /**
     * Returns the markerStats.
     *
     * @return Returns the markerStats.
     */
    public Collection<MarkerStat> getMarkerStats() {
        return markerStats;
    }

    /**
     * Returns the markerCount.
     *
     * @return Returns the markerCount.
     */
    public int getMarkerCount() {
        return markerCount;
    }

    /**
     * Returns the number of all Checkstyle markers in the workspace.
     *
     * @return the number of all Checkstyle markers
     */
    public int getWorkspaceMarkerCount() {
        return workspaceMarkerCount;
    }

}
