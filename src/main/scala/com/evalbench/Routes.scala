package com.evalbench

import cats.effect.IO
import org.http4s.*
import org.http4s.dsl.io.*
import org.http4s.circe.*
import org.http4s.circe.CirceEntityEncoder.circeEntityEncoder
import io.circe.generic.auto.*
import io.circe.syntax.*
import com.evalbench.models.*
import com.evalbench.services.*

object Routes {

  implicit val createSuiteDecoder: EntityDecoder[IO, CreateSuiteReq] = jsonOf[IO, CreateSuiteReq]
  implicit val addTaskDecoder: EntityDecoder[IO, AddTaskReq] = jsonOf[IO, AddTaskReq]
  implicit val createRubricDecoder: EntityDecoder[IO, CreateRubricReq] = jsonOf[IO, CreateRubricReq]
  implicit val evalRequestDecoder: EntityDecoder[IO, EvalRequest] = jsonOf[IO, EvalRequest]
  implicit val compareRequestDecoder: EntityDecoder[IO, CompareRequest] = jsonOf[IO, CompareRequest]
  implicit val createDatasetDecoder: EntityDecoder[IO, CreateDatasetReq] = jsonOf[IO, CreateDatasetReq]
  implicit val addEntriesDecoder: EntityDecoder[IO, AddEntriesReq] = jsonOf[IO, AddEntriesReq]

  def routes(
    suiteService: SuiteService,
    rubricService: RubricService,
    evalService: EvaluationService,
    comparisonService: ComparisonService,
    datasetService: DatasetService
  ): HttpRoutes[IO] = HttpRoutes.of[IO] {

    case GET -> Root / "health" =>
      Ok(Map("status" -> "healthy", "service" -> "eval-bench").asJson)

    // Suites
    case req @ POST -> Root / "api" / "suites" =>
      for {
        body <- req.as[CreateSuiteReq]
        suite <- suiteService.create(body)
        resp <- Created(suite.asJson)
      } yield resp

    case GET -> Root / "api" / "suites" =>
      suiteService.list.flatMap(s => Ok(s.asJson))

    case GET -> Root / "api" / "suites" / id =>
      suiteService.get(id).flatMap {
        case Some(s) => Ok(s.asJson)
        case None => NotFound(Map("error" -> "Suite not found").asJson)
      }

    case req @ PUT -> Root / "api" / "suites" / id =>
      for {
        body <- req.as[CreateSuiteReq]
        result <- suiteService.update(id, body)
        resp <- result match {
          case Some(s) => Ok(s.asJson)
          case None => NotFound(Map("error" -> "Suite not found").asJson)
        }
      } yield resp

    case DELETE -> Root / "api" / "suites" / id =>
      suiteService.delete(id).flatMap {
        case true => Ok(Map("deleted" -> true).asJson)
        case false => NotFound(Map("error" -> "Suite not found").asJson)
      }

    case req @ POST -> Root / "api" / "suites" / suiteId / "tasks" =>
      for {
        body <- req.as[AddTaskReq]
        result <- suiteService.addTask(suiteId, body)
        resp <- result match {
          case Some(s) => Created(s.asJson)
          case None => NotFound(Map("error" -> "Suite not found").asJson)
        }
      } yield resp

    // Rubrics
    case req @ POST -> Root / "api" / "rubrics" =>
      for {
        body <- req.as[CreateRubricReq]
        rubric <- rubricService.create(body)
        resp <- Created(rubric.asJson)
      } yield resp

    case GET -> Root / "api" / "rubrics" =>
      rubricService.list.flatMap(r => Ok(r.asJson))

    case GET -> Root / "api" / "rubrics" / id =>
      rubricService.get(id).flatMap {
        case Some(r) => Ok(r.asJson)
        case None => NotFound(Map("error" -> "Rubric not found").asJson)
      }

    // Evaluation
    case req @ POST -> Root / "api" / "evaluate" =>
      for {
        body <- req.as[EvalRequest]
        result <- evalService.evaluate(body)
        resp <- result match {
          case Some(run) => Created(run.asJson)
          case None => BadRequest(Map("error" -> "Suite or rubric not found").asJson)
        }
      } yield resp

    case GET -> Root / "api" / "runs" =>
      evalService.listRuns.flatMap(r => Ok(r.asJson))

    case GET -> Root / "api" / "runs" / id =>
      evalService.getRun(id).flatMap {
        case Some(r) => Ok(r.asJson)
        case None => NotFound(Map("error" -> "Run not found").asJson)
      }

    // Compare
    case req @ POST -> Root / "api" / "compare" =>
      for {
        body <- req.as[CompareRequest]
        result <- comparisonService.compare(body)
        resp <- result match {
          case Some(report) => Ok(report.asJson)
          case None => BadRequest(Map("error" -> "Need at least 2 valid runs").asJson)
        }
      } yield resp

    // Datasets
    case req @ POST -> Root / "api" / "datasets" =>
      for {
        body <- req.as[CreateDatasetReq]
        ds <- datasetService.create(body)
        resp <- Created(ds.asJson)
      } yield resp

    case GET -> Root / "api" / "datasets" =>
      datasetService.list.flatMap(d => Ok(d.asJson))

    case req @ POST -> Root / "api" / "datasets" / id / "entries" =>
      for {
        body <- req.as[AddEntriesReq]
        result <- datasetService.addEntries(id, body.entries)
        resp <- result match {
          case Some(ds) => Ok(ds.asJson)
          case None => NotFound(Map("error" -> "Dataset not found").asJson)
        }
      } yield resp

    // Stats
    case GET -> Root / "api" / "stats" =>
      for {
        sc <- suiteService.count
        rc <- rubricService.count
        ec <- evalService.runCount
        dc <- datasetService.count
        tc <- suiteService.taskCount
        resp <- Ok(StatsData(sc, rc, ec, dc, tc).asJson)
      } yield resp
  }
}
