/**
 * Copyright 2022 Alexander Herzog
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
package simulator.elements;

import simulator.coreelements.RunElement;
import simulator.coreelements.RunElementData;
import simulator.runmodel.RunDataClient;
import simulator.runmodel.SimulationData;
import simulator.simparser.ExpressionMultiEval;

/**
 * Laufzeitdaten eines {@link RunElementTeleportSourceMulti}-Laufzeit-Objekts
 * @author Alexander Herzog
 * @see RunElementTeleportSourceMulti
 * @see RunElementData
 */
public class RunElementTeleportSourceMultiData extends RunElementData {
	/**
	 * Cache-Array für die Verwendung in
	 * {@link RunElementTeleportSourceMulti#processLeave(simulator.runmodel.SimulationData, RunDataClient)}
	 */
	public final RunDataClient[] newClientsList;

	/**
	 * Zusätzlich pro Ausgang zu prüfende Bedingungen
	 * (Einträge können <code>null</code> sein)
	 */
	public final ExpressionMultiEval[] conditions;

	/**
	 * Konstruktor der Klasse
	 * @param station	Station für die hier Daten vorgehalten werden sollen
	 * @param size	Größe des {@link #newClientsList} Arrays
	 * @param simData	Simulationsdatenobjekt
	 * @param conditions	Zusätzlich pro Ausgang zu prüfende Bedingungen
	 */
	public RunElementTeleportSourceMultiData(final RunElement station, final int size, final SimulationData simData, final String[] conditions) {
		super(station,simData);
		newClientsList=new RunDataClient[size];

		this.conditions=new ExpressionMultiEval[size];

		final String[] variableNames=simData.runModel.variableNames;
		for (int i=0;i<size;i++) {
			if (conditions[i]==null || conditions[i].isBlank()) {
				this.conditions[i]=null;
			} else {
				this.conditions[i]=new ExpressionMultiEval(variableNames,simData.runModel.modelUserFunctions);
				this.conditions[i].parse(conditions[i]);
			}
		}
	}
}
