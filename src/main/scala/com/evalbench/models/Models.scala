package com.evalbench.models

import io.circe.{Encoder, Decoder}
import io.circe.generic.auto.*

case class Suite(id: String, name: String, description: String, tasks: List[Task] = Nil, createdAt: String = java.time.Instant.now.toString)
case class Task(id: String, taskType: String, prompt: String, expectedOutput: String, metadata: Map[String, String] = Map.empty)
case class Rubric(id: String, name: String, criteria: List[Criterion], createdAt: String = java.time.Instant.now.toString)
case class Criterion(name: String, weight: Double, description: String)
case class EvalRun(id: String, suiteId: String, rubricId: String, model: String, results: List[TaskResult], overallScore: Double, createdAt: String = java.time.Instant.now.toString)
case class TaskResult(taskId: String, response: String, scores: Map[String, Double], compositeScore: Double, latencyMs: Long, tokenCount: Int)
case class Dataset(id: String, name: String, entries: List[DatasetEntry] = Nil, createdAt: String = java.time.Instant.now.toString)
case class DatasetEntry(prompt: String, response: String, tags: List[String] = Nil)
case class ComparisonReport(runIds: List[String], models: List[String], scores: Map[String, Double], rankings: List[ModelRanking], criteria: Map[String, Map[String, Double]])
case class ModelRanking(model: String, score: Double, rank: Int)
case class StatsData(totalSuites: Int, totalRubrics: Int, totalRuns: Int, totalDatasets: Int, totalTasks: Int)

// Request types
case class CreateSuiteReq(name: String, description: String)
case class AddTaskReq(taskType: String, prompt: String, expectedOutput: String, metadata: Map[String, String] = Map.empty)
case class CreateRubricReq(name: String, criteria: List[Criterion])
case class EvalRequest(suiteId: String, rubricId: String, model: String)
case class CompareRequest(runIds: List[String])
case class CreateDatasetReq(name: String)
case class AddEntriesReq(entries: List[DatasetEntry])
