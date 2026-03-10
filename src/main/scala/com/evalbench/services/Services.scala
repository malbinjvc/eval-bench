package com.evalbench.services

import cats.effect.{IO, Ref}
import cats.syntax.all.*
import com.evalbench.models.*
import com.evalbench.clients.ClaudeClient

class SuiteService(ref: Ref[IO, Map[String, Suite]]) {
  def create(req: CreateSuiteReq): IO[Suite] = {
    val suite = Suite(id = java.util.UUID.randomUUID.toString, name = req.name, description = req.description)
    ref.modify(m => (m + (suite.id -> suite), suite))
  }
  def get(id: String): IO[Option[Suite]] = ref.get.map(_.get(id))
  def list: IO[List[Suite]] = ref.get.map(_.values.toList)
  def delete(id: String): IO[Boolean] = ref.modify(m => if (m.contains(id)) (m - id, true) else (m, false))
  def addTask(suiteId: String, req: AddTaskReq): IO[Option[Suite]] = {
    val task = Task(id = java.util.UUID.randomUUID.toString, taskType = req.taskType, prompt = req.prompt, expectedOutput = req.expectedOutput, metadata = req.metadata)
    ref.modify { m =>
      m.get(suiteId) match {
        case Some(s) => val updated = s.copy(tasks = s.tasks :+ task); (m + (suiteId -> updated), Some(updated))
        case None => (m, None)
      }
    }
  }
  def update(id: String, req: CreateSuiteReq): IO[Option[Suite]] = ref.modify { m =>
    m.get(id) match {
      case Some(s) => val u = s.copy(name = req.name, description = req.description); (m + (id -> u), Some(u))
      case None => (m, None)
    }
  }
  def count: IO[Int] = ref.get.map(_.size)
  def taskCount: IO[Int] = ref.get.map(_.values.flatMap(_.tasks).size)
}

class RubricService(ref: Ref[IO, Map[String, Rubric]]) {
  def create(req: CreateRubricReq): IO[Rubric] = {
    val rubric = Rubric(id = java.util.UUID.randomUUID.toString, name = req.name, criteria = req.criteria)
    ref.modify(m => (m + (rubric.id -> rubric), rubric))
  }
  def get(id: String): IO[Option[Rubric]] = ref.get.map(_.get(id))
  def list: IO[List[Rubric]] = ref.get.map(_.values.toList)
  def count: IO[Int] = ref.get.map(_.size)
}

class EvaluationService(suites: SuiteService, rubrics: RubricService, client: ClaudeClient, runsRef: Ref[IO, Map[String, EvalRun]]) {
  def evaluate(req: EvalRequest): IO[Option[EvalRun]] = {
    for {
      suiteOpt <- suites.get(req.suiteId)
      rubricOpt <- rubrics.get(req.rubricId)
      result <- (suiteOpt, rubricOpt) match {
        case (Some(suite), Some(rubric)) =>
          evaluateSuite(suite, rubric, req.model).map(Some(_))
        case _ => IO.pure(None)
      }
    } yield result
  }

  private def evaluateSuite(suite: Suite, rubric: Rubric, model: String): IO[EvalRun] = {
    for {
      results <- suite.tasks.traverse(evalTask(_, rubric, model))
      overallScore = if (results.nonEmpty) results.map(_.compositeScore).sum / results.size else 0.0
      run = EvalRun(
        id = java.util.UUID.randomUUID.toString, suiteId = suite.id, rubricId = rubric.id,
        model = model, results = results, overallScore = math.round(overallScore * 1000.0) / 1000.0
      )
      _ <- runsRef.update(_ + (run.id -> run))
    } yield run
  }

  private def evalTask(task: Task, rubric: Rubric, model: String): IO[TaskResult] = {
    val start = System.currentTimeMillis
    for {
      response <- client.complete(task.prompt, model)
      latency = System.currentTimeMillis - start
      scores = ScoringEngine.scoreResponse(response, task.expectedOutput, rubric.criteria)
      composite = ScoringEngine.compositeScore(scores, rubric.criteria)
      tokens = client.tokenCount(response)
    } yield TaskResult(taskId = task.id, response = response, scores = scores, compositeScore = composite, latencyMs = latency, tokenCount = tokens)
  }

  def getRun(id: String): IO[Option[EvalRun]] = runsRef.get.map(_.get(id))
  def listRuns: IO[List[EvalRun]] = runsRef.get.map(_.values.toList)
  def runCount: IO[Int] = runsRef.get.map(_.size)
}

class ComparisonService(evalService: EvaluationService) {
  def compare(req: CompareRequest): IO[Option[ComparisonReport]] = {
    for {
      runs <- req.runIds.traverse(evalService.getRun)
      validRuns = runs.flatten
      result <- if (validRuns.size < 2) IO.pure(None)
                else IO.pure(Some(buildReport(validRuns)))
    } yield result
  }

  private def buildReport(runs: List[EvalRun]): ComparisonReport = {
    val models = runs.map(_.model)
    val scores = runs.map(r => r.model -> r.overallScore).toMap
    val rankings = scores.toList.sortBy(-_._2).zipWithIndex.map { case ((m, s), i) => ModelRanking(m, s, i + 1) }
    val criteria = runs.flatMap(_.results.flatMap(_.scores.keys)).distinct.map { crit =>
      crit -> runs.map(r => r.model -> r.results.flatMap(_.scores.get(crit)).headOption.getOrElse(0.0)).toMap
    }.toMap
    ComparisonReport(runIds = runs.map(_.id), models = models, scores = scores, rankings = rankings, criteria = criteria)
  }
}

class DatasetService(ref: Ref[IO, Map[String, Dataset]]) {
  def create(req: CreateDatasetReq): IO[Dataset] = {
    val ds = Dataset(id = java.util.UUID.randomUUID.toString, name = req.name)
    ref.modify(m => (m + (ds.id -> ds), ds))
  }
  def get(id: String): IO[Option[Dataset]] = ref.get.map(_.get(id))
  def list: IO[List[Dataset]] = ref.get.map(_.values.toList)
  def addEntries(id: String, entries: List[DatasetEntry]): IO[Option[Dataset]] = ref.modify { m =>
    m.get(id) match {
      case Some(ds) => val u = ds.copy(entries = ds.entries ++ entries); (m + (id -> u), Some(u))
      case None => (m, None)
    }
  }
  def count: IO[Int] = ref.get.map(_.size)
}
