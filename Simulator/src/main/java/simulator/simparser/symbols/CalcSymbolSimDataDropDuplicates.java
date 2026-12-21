/**
 * Copyright 2026 Alexander Herzog
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package simulator.simparser.symbols;

import parser.MathCalcError;
import simulator.coreelements.RunElementData;
import simulator.elements.RunElementDropDuplicatesData;
import simulator.simparser.coresymbols.CalcSymbolSimData;

/**
 * Fragt ab, ob sich ein bestimmter Kundendatenwert in der Liste einer
 * DropDuplicates-Station befindet.
 * @see RunElementDropDuplicatesData
 */
public class CalcSymbolSimDataDropDuplicates extends CalcSymbolSimData {
	/**
	 * Namen für das Symbol
	 * @see #getNames()
	 */
	private static final String[] names=new String[]{"DropDuplicatesValue"};

	/**
	 * Konstruktor der Klasse
	 */
	public CalcSymbolSimDataDropDuplicates() {
		/*
		 * Wird nur benötigt, um einen JavaDoc-Kommentar für diesen (impliziten) Konstruktor
		 * setzen zu können, damit der JavaDoc-Compiler keine Warnung mehr ausgibt.
		 */
	}

	@Override
	public String[] getNames() {
		return names;
	}

	/**
	 * Stations-ID beim letzten Aufruf von {@link #calc(double[])}
	 * @see #calc(double[])
	 * @see #lastStationData
	 */
	private double lastStationID=-1;

	/**
	 * Stationsobjekt beim letzten Aufruf von {@link #calc(double[])}
	 * @see #calc(double[])
	 * @see #lastStationID
	 */
	private RunElementDropDuplicatesData lastStationData;

	@Override
	protected double calc(double[] parameters) throws MathCalcError {
		if (getSimData()==null) throw error();
		if (parameters.length!=2) throw error();

		if (lastStationID>=0 && parameters[0]==lastStationID) return lastStationData.isDuplicateNoCleanCheckOnly(parameters[1])?1:0;

		final RunElementData stationData=getRunElementDataForID(parameters[0]);
		if (!(stationData instanceof RunElementDropDuplicatesData)) throw error();
		lastStationData=(RunElementDropDuplicatesData)stationData;
		lastStationID=parameters[0];

		return lastStationData.isDuplicateNoCleanCheckOnly(parameters[1])?1:0;
	}

	@Override
	protected double calcOrDefault(final double[] parameters, final double fallbackValue) {
		if (getSimData()==null) return fallbackValue;
		if (parameters.length!=2) return fallbackValue;

		if (lastStationID>=0 && parameters[0]==lastStationID) return lastStationData.isDuplicateNoCleanCheckOnly(parameters[1])?1:0;

		final RunElementData stationData=getRunElementDataForID(parameters[0]);
		if (!(stationData instanceof RunElementDropDuplicatesData)) return fallbackValue;
		lastStationData=(RunElementDropDuplicatesData)stationData;
		lastStationID=parameters[0];

		return lastStationData.isDuplicateNoCleanCheckOnly(parameters[1])?1:0;
	}
}
