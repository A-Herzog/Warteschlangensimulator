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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import language.Language;
import simulator.builder.RunModelCreatorStatus;
import simulator.coreelements.RunElement;
import simulator.editmodel.EditModel;
import simulator.events.StationLeaveEvent;
import simulator.runmodel.RunDataClient;
import simulator.runmodel.RunModel;
import simulator.runmodel.SimulationData;
import simulator.simparser.ExpressionMultiEval;
import ui.modeleditor.coreelements.ModelElement;
import ui.modeleditor.elements.ModelElementSub;
import ui.modeleditor.elements.ModelElementTeleportSourceMulti;

/**
 * Äquivalent zu {@link ModelElementTeleportSourceMulti}
 * @author Alexander Herzog
 * @see ModelElementTeleportSourceMulti
 */
public class RunElementTeleportSourceMulti extends RunElement {
	/** Namen der Teleport-Zielstationen */
	private String[] destinationStrings;
	/** IDs der Teleport-Zielstationen */
	private int[] destinationIDs;
	/** Teleport-Zielstationen (übersetzt aus {@link #destinationIDs}) */
	private RunElement[] destinations;
	/** Zusätzlich pro Ausgang zu prüfende Bedingungen */
	private String[] conditions;

	/**
	 * Konstruktor der Klasse
	 * @param element	Zugehöriges Editor-Element
	 */
	public RunElementTeleportSourceMulti(final ModelElementTeleportSourceMulti element) {
		super(element,buildName(element,Language.tr("Simulation.Element.TeleportSourceMulti.Name")));
	}

	@Override
	public Object build(EditModel editModel, RunModel runModel, ModelElement element, ModelElementSub parent, boolean testOnly) {
		if (!(element instanceof ModelElementTeleportSourceMulti)) return null;

		final ModelElementTeleportSourceMulti sourceElement=(ModelElementTeleportSourceMulti)element;
		final RunElementTeleportSourceMulti source=new RunElementTeleportSourceMulti(sourceElement);

		/* Vielfachhheit auflösen */

		final List<String> destinationStrings=sourceElement.getDestinations();
		final List<Integer> destinationsMultiplicity=sourceElement.getDestinationsMultiplicity();
		final List<String> destinationsConditions=sourceElement.getDestinationsConditions();
		final List<String> destinationsResults=new ArrayList<>();
		final List<String> destinationsResultsConditions=new ArrayList<>();

		for (int i=0;i<Math.min(Math.min(destinationStrings.size(),destinationsMultiplicity.size()),destinationsConditions.size());i++) {
			final String destination=destinationStrings.get(i);
			final int multiplicity=destinationsMultiplicity.get(i);
			final String condition=destinationsConditions.get(i);
			if (multiplicity<=0) continue;
			for (int j=0;j<multiplicity;j++) {
				destinationsResults.add(destination);
				destinationsResultsConditions.add(condition);
			}
		}

		source.destinationStrings=destinationsResults.toArray(String[]::new);
		source.conditions=destinationsResultsConditions.toArray(String[]::new);
		if (source.destinationStrings.length==0) return String.format(Language.tr("Simulation.Creator.NoTeleportDestination"),element.getId());

		/* Namen -> IDs */

		source.destinationIDs=new int[source.destinationStrings.length];
		for (int i=0;i<source.destinationStrings.length;i++) {
			final int id=RunElementTeleportSource.getDestinationID(editModel,source.destinationStrings[i]);
			if (id<0) return String.format(Language.tr("Simulation.Creator.InvalidTeleportDestination"),element.getId(),source.destinationStrings[i]);
			source.destinationIDs[i]=id;
		}

		/* Bedingungen prüfen */

		for (int i=0;i<source.conditions.length;i++) {
			final String condition=source.conditions[i];
			if (condition==null || condition.isBlank()) continue;
			final int error=ExpressionMultiEval.check(condition,runModel.variableNames,runModel.modelUserFunctions);
			if (error>=0) return String.format(Language.tr("Simulation.Creator.TeleportCondition"),condition,element.getId(),error+1);
		}

		return source;
	}

	@Override
	public RunModelCreatorStatus test(ModelElement element) {
		if (!(element instanceof ModelElementTeleportSourceMulti)) return null;

		final ModelElementTeleportSourceMulti sourceElement=(ModelElementTeleportSourceMulti)element;

		final List<String> destinationStrings=sourceElement.getDestinations();
		final List<Integer> destinationsMultiplicity=sourceElement.getDestinationsMultiplicity();
		if (destinationStrings.size()==0) return new RunModelCreatorStatus(String.format(Language.tr("Simulation.Creator.NoTeleportDestination"),element.getId()),RunModelCreatorStatus.Status.TELEPORT_INVALID_DESTINATION);
		int sum=0;
		for (int i=0;i<Math.min(destinationStrings.size(),destinationsMultiplicity.size());i++) {
			final String destination=destinationStrings.get(i);
			final int multiplicity=destinationsMultiplicity.get(i);

			if (multiplicity<=0) continue;
			sum+=multiplicity;

			final int destinationID=RunElementTeleportSource.getDestinationID(element.getModel(),destination);
			if (destinationID<0) return new RunModelCreatorStatus(String.format(Language.tr("Simulation.Creator.InvalidTeleportDestination"),element.getId(),destination),RunModelCreatorStatus.Status.TELEPORT_INVALID_DESTINATION);
		}

		if (sum==0) return new RunModelCreatorStatus(String.format(Language.tr("Simulation.Creator.NoTeleportDestination"),element.getId()),RunModelCreatorStatus.Status.TELEPORT_INVALID_DESTINATION);

		return RunModelCreatorStatus.ok;
	}

	@Override
	public void prepareRun(final RunModel runModel) {
		destinations=IntStream.of(destinationIDs).mapToObj(id->runModel.elements.get(id)).toArray(RunElement[]::new);
	}

	@Override
	public RunElementTeleportSourceMultiData getData(final SimulationData simData) {
		RunElementTeleportSourceMultiData data;
		data=(RunElementTeleportSourceMultiData)(simData.runData.getStationData(this));
		if (data==null) {
			data=new RunElementTeleportSourceMultiData(this,destinations.length,simData,conditions);
			simData.runData.setStationData(this,data);
		}
		return data;
	}


	@Override
	public void processArrival(SimulationData simData, RunDataClient client) {
		StationLeaveEvent.addLeaveEvent(simData,client,this,0);
	}

	@Override
	public void processLeave(SimulationData simData, RunDataClient client) {
		final RunElementTeleportSourceMultiData data=getData(simData);
		final double[] variableValues=simData.runData.variableValues;

		boolean originalClientUsed=false;
		Arrays.fill(data.newClientsList,null);

		/* Clone erstellen */
		for (int i=0;i<destinations.length;i++) {
			if (data.conditions[i]!=null) {
				if (!data.conditions[i].eval(variableValues,simData,client)) continue;
			}

			if (originalClientUsed) {
				data.newClientsList[i]=simData.runData.clients.getClone(client,simData);
			} else {
				data.newClientsList[i]=client;
				originalClientUsed=true;
			}
		}

		if (!originalClientUsed) {
			/* Keine einzige Weiterleitung */
			RunElementDispose.processDispose(simData,client,false,this);
			return;
		}

		/* Logging */
		if (simData.loggingActive) {
			final StringBuilder sb=new StringBuilder();
			for (int i=0;i<data.newClientsList.length;i++) if (data.newClientsList[i]!=null) {
				if (sb.length()>0) sb.append(", ");
				sb.append("id=");
				sb.append(data.newClientsList[i].hashCode());
			}
			log(simData,Language.tr("Simulation.Log.TeleportMulti"),String.format(Language.tr("Simulation.Log.TeleportMulti.Info"),client.logInfo(simData),name,sb.toString()));
		}

		/* Kunden zu den nächsten Stationen leiten */
		StationLeaveEvent.multiSendToStation(simData,data.newClientsList,this,destinations);
	}
}
