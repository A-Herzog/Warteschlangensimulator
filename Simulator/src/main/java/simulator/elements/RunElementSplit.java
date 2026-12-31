/**
 * Copyright 2020 Alexander Herzog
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
import java.util.List;
import java.util.Map;

import language.Language;
import simulator.builder.RunModelCreatorStatus;
import simulator.coreelements.RunElementPassThrough;
import simulator.editmodel.EditModel;
import simulator.events.StationLeaveEvent;
import simulator.runmodel.RunDataClient;
import simulator.runmodel.RunModel;
import simulator.runmodel.SimulationData;
import simulator.simparser.ExpressionMultiEval;
import ui.modeleditor.coreelements.ModelElement;
import ui.modeleditor.elements.ModelElementSourceRecord;
import ui.modeleditor.elements.ModelElementSplit;
import ui.modeleditor.elements.ModelElementSub;

/**
 * Äquivalent zu {@link ModelElementSplit}
 * @author Alexander Herzog
 * @see ModelElementSplit
 */
public class RunElementSplit extends RunElementPassThrough {
	/** Datensätze gemäß denen die neuen Kunden, die sich aus dem Zerlegen bestehender Kunden ergeben haben, erzeugt werden sollen */
	private RunElementSourceRecord[] records;

	/** Sollen die Kundendatenfelder auf die neuen Ankunftsdatensätze übertragen werden? */
	private boolean copyClientData;

	/**
	 * Konstruktor der Klasse
	 * @param element	Zugehöriges Editor-Element
	 */
	public RunElementSplit(final ModelElementSplit element) {
		super(element,buildName(element,Language.tr("Simulation.Element.Split.Name")));
	}

	@Override
	public Object build(final EditModel editModel, final RunModel runModel, final ModelElement element, final ModelElementSub parent, final boolean testOnly) {
		if (!(element instanceof ModelElementSplit)) return null;
		final ModelElementSplit splitElement=(ModelElementSplit)element;
		final RunElementSplit split=new RunElementSplit(splitElement);

		/* Auslaufende Kante */
		final String edgeError=split.buildEdgeOut(splitElement);
		if (edgeError!=null) return edgeError;

		/* Neue Kundentypen */
		final List<RunElementSourceRecord> list=new ArrayList<>();
		for (ModelElementSourceRecord editRecord: ((ModelElementSplit)element).getRecords()) {
			if (!editRecord.isActive()) continue;
			final RunElementSourceRecord record=new RunElementSourceRecord();
			final RunModelCreatorStatus error=record.load(editRecord,null,element.getId(),editModel,runModel,list.size());
			if (!error.isOk()) return error.message;
			list.add(record);
		}
		split.records=list.toArray(RunElementSourceRecord[]::new);

		/* Kundendatenfelder kopieren? */
		split.copyClientData=splitElement.isCopyClientData();

		return split;
	}

	@Override
	public RunModelCreatorStatus test(final ModelElement element) {
		if (!(element instanceof ModelElementSplit)) return null;
		final ModelElementSplit splitElement=(ModelElementSplit)element;

		/* Auslaufende Kante */
		final RunModelCreatorStatus edgeError=testEdgeOut(splitElement);
		if (edgeError!=null) return edgeError;

		/* Neue Kundentypen */
		for (ModelElementSourceRecord editRecord: ((ModelElementSplit)element).getRecords()) {
			if (!editRecord.isActive()) continue;
			final RunModelCreatorStatus error=RunElementSourceRecord.test(editRecord,null,element.getId());
			if (!error.isOk()) return error;
		}

		return RunModelCreatorStatus.ok;
	}

	@Override
	public RunElementSplitData getData(final SimulationData simData) {
		RunElementSplitData data;
		data=(RunElementSplitData)(simData.runData.getStationData(this));
		if (data==null) {
			final RunElementSourceRecord.SourceSetExpressions[] setData=new RunElementSourceRecord.SourceSetExpressions[records.length];
			final String[] batchSizes=new String[records.length];
			final String[] additionalArrivalConditions=new String[records.length];
			for (int i=0;i<records.length;i++) {
				setData[i]=records[i].getRuntimeExpressions(simData.runModel.variableNames,simData.runModel.modelUserFunctions);
				batchSizes[i]=records[i].batchSize;
				additionalArrivalConditions[i]=records[i].arrivalCondition;
			}
			data=new RunElementSplitData(this,simData.runModel.variableNames,setData,batchSizes,additionalArrivalConditions,simData);
			simData.runData.setStationData(this,data);
		}
		return data;
	}

	/**
	 * Baut das bestehende Kundenobjekt ab (und erfasst seine Daten in der Statistik).
	 * @param simData	Simulationsdatenobjekt
	 * @param client	An der Station eingetroffender Kunde
	 */
	private void disposeOldClient(final SimulationData simData, final RunDataClient client) {
		/* Logging */
		if (simData.loggingActive) log(simData,Language.tr("Simulation.Log.Dispose"),String.format(Language.tr("Simulation.Log.Dispose.Info"),client.logInfo(simData),name));

		/* Simulation beenden */
		if (client.isLastClient) {
			if (simData.loggingActive) log(simData,Language.tr("Simulation.Log.EndOfSimulation"),Language.tr("Simulation.Log.EndOfSimulation.FinalClientLeftSystem"));
			simData.eventManager.deleteAllEvents();
			simData.runData.stopp=true;
		}

		/* Notify-System über Kundenausgang informieren */
		client.lastStationID=id;
		client.nextStationID=-1;
		simData.runData.fireClientMoveNotify(simData,client,false);

		/* Kunde in Statistik erfassen und Objekt recyceln */
		simData.runData.clients.disposeClient(client,simData);
	}

	/**
	 * Führt die eigentliche Verarbeitung durch.
	 * @param simData	Simulationsdatenobjekt
	 * @param data	Laufzeitdatenobjekt zu diesem Element
	 * @param oldClient	An der Station eingetroffener Kunde
	 * @param index	Index in {@link #records} gemäß dem der neue Kunde generiert werden soll
	 * @param isWarmUpClient	Handelt es sich bei dem eingetroffenen Kunden um einen Warm-up-Kunden
	 * @param isLastClient	Ist der eingetroffene Kunde als letzter Kunde markiert
	 * @param userData	Ggf. einzustellende numerische Kundendaten (kann <code>null</code> sein)
	 * @param userDataInUse	Ggf. einzustellende Nutzungsflags zu den numerischen Kundendaten (kann <code>null</code> sein)
	 * @param userDataStrings	Ggf. einzustellende Text-Kundendaten (kann <code>null</code> sein)
	 */
	private void processArrivalEvent(final SimulationData simData, RunElementSplitData data, final RunDataClient oldClient, final int index, final boolean isWarmUpClient, final boolean isLastClient, final double[] userData, final boolean[] userDataInUse, final Map<String,String> userDataStrings) {
		boolean batchArrivals=true;
		final int batchSize;
		if (data.batchSizes[index]!=null) {
			if (data.batchSizes[index].isConstValue()) batchArrivals=(data.batchSizes[index].getConstValue()!=1.0);
			batchSize=(int)Math.round(data.batchSizes[index].calcOrDefault(simData.runData.variableValues,-1));
			if (batchSize<=0) {
				simData.doEmergencyShutDown(String.format(Language.tr("Simulation.Log.InvalidBatchSize"),name));
				return;
			}
		} else {
			batchSize=records[index].getMultiBatchSize(simData);
		}

		if (batchArrivals) {
			/* Zwischenankunftszeiten auf Batch-Basis in der Statistik erfassen */
			simData.runData.logStationBatchArrival(simData.currentTime,simData,this,data);
		}

		for (int i=1;i<=batchSize;i++) {

			/* Kunde anlegen */
			final RunDataClient newClient=simData.runData.clients.getClient(records[index].clientType,simData,id);
			newClient.isWarmUp=isWarmUpClient;
			newClient.isLastClient=isLastClient;

			/* Kundendaten übertragen */
			if (copyClientData) {
				newClient.setUserData(userData,userDataInUse);
				newClient.setUserDataStrings(userDataStrings);
			}

			/* Zahlen und Strings zuweisen */
			records[index].writeStringsToClient(newClient);
			data.setData[index].writeNumbersToClient(simData,oldClient,newClient,name);

			/* Statistikerfassung an/aus */
			if (!records[index].isRecordInStatistics()) newClient.inStatistics=false;

			/* Notify-System über Kundenankunft informieren */
			newClient.nextStationID=id;
			simData.runData.fireClientMoveNotify(simData,newClient,false);

			/* Logging */
			if (simData.loggingActive) log(simData,Language.tr("Simulation.Log.SourceArrival"),String.format(Language.tr("Simulation.Log.SourceArrival.Info"),newClient.logInfo(simData),simData.runData.getWarmUpStatus(),name,simData.runData.clientsArrived));

			/* Zwischenankunftszeiten in der Statistik erfassen */
			simData.runData.logStationArrival(simData.currentTime,simData,this,data,newClient);
			if (parentId>=0) simData.runData.logClientEntersStation(simData,simData.runModel.elementsFast[parentId],null,newClient);

			/* Kunden zur ersten (echten) Station leiten */
			StationLeaveEvent.addLeaveEvent(simData,newClient,this,0);
		}

		/* System über Status-Änderung benachrichtigen */
		simData.runData.fireStateChangeNotify(simData);

		/* Maximalzahl an Kunden im System eingehalten */
		if (!simData.testMaxAllowedClientsInSystem()) return;
	}

	@Override
	public void processArrival(final SimulationData simData, final RunDataClient client) {
		final RunElementSplitData data=getData(simData);

		double[] userData=null;
		boolean[] userDataInUse=null;
		Map<String,String> userDataStrings=null;
		if (copyClientData) {
			userData=data.tempUserData=client.copyUserData(data.tempUserData);
			userDataInUse=data.tempUserDataInUse=client.copyUserDataInUse(data.tempUserDataInUse);
			userDataStrings=client.getUserDataStringsCopy();
		}
		final boolean isWarmUp=client.isWarmUp;
		final boolean isLastClient=client.isLastClient;

		if (parentId>=0) simData.runData.logClientLeavesStation(simData,simData.runModel.elementsFast[parentId],null,client);

		for (int index=0;index<records.length;index++) {
			final ExpressionMultiEval additionalArrivalCondition=data.additionalArrivalConditions[index];
			if (additionalArrivalCondition!=null) {
				simData.runData.setClientVariableValues(client);
				if (!data.additionalArrivalConditions[index].eval(simData.runData.variableValues,simData,client)) {
					continue;
				}
			}
			processArrivalEvent(simData,data,client,index,isWarmUp,isLastClient,userData,userDataInUse,userDataStrings);
		}

		client.isLastClient=false; /* Simulation erst beenden, wenn der Kunde (hier in Form seiner Nachfolger) das System verlassen hat. */
		disposeOldClient(simData,client);
	}
}