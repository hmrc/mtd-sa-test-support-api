/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createTestCisDeductions

import api.models.errors.*
import api.support.IntegrationBaseSpec
import com.github.tomakehurst.wiremock.client.WireMock.{equalTo, equalToJson, postRequestedFor, urlEqualTo}
import play.api.libs.json.*
import play.api.libs.ws.DefaultBodyReadables.readableAsString
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue
import play.api.libs.ws.{WSRequest, WSResponse}
import play.api.test.Helpers.*

class CreateTestCisDeductionsControllerISpec extends IntegrationBaseSpec {

  private val clientId = "Abc1Def2Ghi3Jkl4Mno5Pqr6Stu7"

  private val firstPeriod: JsObject = Json.obj(
    "deductionFromDate" -> "2026-04-06",
    "deductionToDate"   -> "2026-05-05",
    "deductionAmount"   -> 420.99,
    "costOfMaterials"   -> 150.99,
    "grossAmountPaid"   -> 2250.99
  )

  private val secondPeriod: JsObject = Json.obj(
    "deductionFromDate" -> "2026-05-06",
    "deductionToDate"   -> "2026-06-05",
    "deductionAmount"   -> 380.99,
    "costOfMaterials"   -> 120.99,
    "grossAmountPaid"   -> 2022.99
  )

  private def body(periods: JsObject*): JsObject = Json.obj(
    "contractorName" -> "ABC Ltd",
    "employerRef"    -> "123/AB56797",
    "periodData"     -> JsArray(periods)
  )

  private val validBody: JsObject = body(firstPeriod, secondPeriod)

  private val invalidFormatsBody: JsObject = body(
    firstPeriod ++ Json.obj(
      "deductionFromDate" -> "2026",
      "deductionToDate"   -> "2026-02-30",
      "deductionAmount"   -> -1,
      "costOfMaterials"   -> BigDecimal("150.999"),
      "grossAmountPaid"   -> BigDecimal("100000000000.00")
    )
  ) ++ Json.obj("contractorName" -> " ", "employerRef" -> "ABC/12345")

  private val invalidFormatsErrors = ErrorWrapper(
    correlationId = "ignored",
    error = BadRequestError,
    errors = Some(
      List(
        ContractorNameFormatError.withPath("/contractorName"),
        DateFormatError
          .copy(message = "The provided date is invalid")
          .withPaths(List("/periodData/0/deductionFromDate", "/periodData/0/deductionToDate")),
        EmployerReferenceFormatError.withPath("/employerRef"),
        ValueFormatError.withPaths(List("/periodData/0/deductionAmount", "/periodData/0/costOfMaterials", "/periodData/0/grossAmountPaid"))
      ))
  )

  "Calling the 'Create Test CIS Deductions' endpoint" should {
    "return 201 with no body" in new Test {
      override def setupStubs(): Unit = when(POST, downstreamUri).thenReturnNoContent(status = CREATED)

      val response: WSResponse = await(request().post(validBody))

      response.status shouldBe CREATED
      response.body shouldBe ""
      response.header("X-CorrelationId").nonEmpty shouldBe true
    }

    "forward the request body and client ID unchanged to the stub" in new Test {
      override def setupStubs(): Unit = when(POST, downstreamUri).thenReturnNoContent(status = CREATED)

      wireMockServer.resetRequests()
      await(request().post(validBody))

      wireMockServer.verify(
        1,
        postRequestedFor(urlEqualTo(downstreamUri))
          .withHeader("X-Client-Id", equalTo(clientId))
          .withRequestBody(equalToJson(Json.stringify(validBody)))
      )
    }

    "return the specified validation error" when {
      def validationErrorTest(description: String, requestNino: String, requestTaxYear: String, requestBody: JsValue, expected: JsValue): Unit = {
        description in new Test {
          override val nino: String    = requestNino
          override val taxYear: String = requestTaxYear

          val response: WSResponse = await(request().post(requestBody))

          response.status shouldBe BAD_REQUEST
          response.json shouldBe expected
          response.header("Content-Type") shouldBe Some("application/json")
          response.header("X-CorrelationId").nonEmpty shouldBe true
        }
      }

      val nino    = "AA123456A"
      val taxYear = "2026-27"
      val duplicateError = RuleDuplicatePeriodError
        .copy(
          message = "More than one deduction period has been supplied or exists for the period '2026-04-06' to '2026-05-05'"
        )
        .withPaths(Seq("/periodData/0", "/periodData/1"))
      val invalidRange = RuleDeductionsDateRangeInvalidError.withPaths(Seq("/periodData/0/deductionFromDate", "/periodData/0/deductionToDate"))

      val cases: Seq[(String, String, String, JsValue, JsValue)] = Seq(
        ("the NINO is invalid", "AA1123A", taxYear, validBody, NinoFormatError.asJson),
        ("the tax year format is invalid", nino, "2026", validBody, TaxYearFormatError.asJson),
        (
          "the tax year range is invalid",
          nino,
          "2026-28",
          validBody,
          RuleTaxYearRangeInvalidError.copy(message = "A tax year range of one year is required").asJson),
        ("the tax year is not supported", nino, "2025-26", validBody, RuleTaxYearNotSupportedError.asJson),
        ("the body is empty", nino, taxYear, JsObject.empty, RuleIncorrectOrEmptyBodyError.asJson),
        ("the period array is empty", nino, taxYear, body(), RuleIncorrectOrEmptyBodyError.withPath("/periodData").asJson),
        (
          "a field has the wrong type",
          nino,
          taxYear,
          validBody ++ Json.obj("contractorName" -> true),
          RuleIncorrectOrEmptyBodyError.withPath("/contractorName").asJson),
        (
          "an unexpected field is supplied",
          nino,
          taxYear,
          body(firstPeriod ++ Json.obj("unexpected" -> true)),
          RuleIncorrectOrEmptyBodyError.withPath("/periodData/0/unexpected").asJson),
        ("multiple fields have invalid formats", nino, taxYear, invalidFormatsBody, Json.toJson(invalidFormatsErrors)),
        (
          "a period is outside the tax year",
          nino,
          taxYear,
          body(firstPeriod ++ Json.obj("deductionFromDate" -> "2025-04-06", "deductionToDate" -> "2025-05-05")),
          RuleUnalignedDeductionsPeriodError.withPath("/periodData/0").asJson),
        (
          "a period is not aligned to the sixth and fifth",
          nino,
          taxYear,
          body(firstPeriod ++ Json.obj("deductionFromDate" -> "2026-04-07", "deductionToDate" -> "2026-05-06")),
          invalidRange.asJson),
        (
          "a period ends before it starts",
          nino,
          taxYear,
          body(firstPeriod ++ Json.obj("deductionFromDate" -> "2026-06-06", "deductionToDate" -> "2026-05-05")),
          invalidRange.asJson),
        ("periods are duplicated in the request", nino, taxYear, body(firstPeriod, firstPeriod), duplicateError.asJson),
        (
          "a period has neither deduction nor gross amount",
          nino,
          taxYear,
          body(firstPeriod - "deductionAmount" - "grossAmountPaid"),
          RuleMissingDeductionOrGrossAmountError.withPath("/periodData/0").asJson)
      )

      cases.foreach(validationErrorTest.tupled)
    }

    "return RULE_DUPLICATE_PERIOD when the period already exists downstream" in new Test {
      override def setupStubs(): Unit = DownstreamStub.onError(
        method = POST,
        uri = downstreamUri,
        errorStatus = UNPROCESSABLE_ENTITY,
        errorBody = downstreamErrorBody("DUPLICATE_PERIOD")
      )

      wireMockServer.resetRequests()
      val response: WSResponse = await(request().post(validBody))

      wireMockServer.verify(1, postRequestedFor(urlEqualTo(downstreamUri)))
      response.status shouldBe BAD_REQUEST
      response.json shouldBe RuleDuplicatePeriodError.asJson
      response.header("Content-Type") shouldBe Some("application/json")
      response.header("X-CorrelationId").nonEmpty shouldBe true
    }

    "return an internal error for downstream failures" when {
      Seq((INTERNAL_SERVER_ERROR, "SERVER_ERROR"), (SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE")).foreach { (status, code) =>
        s"the stub returns $code" in new Test {
          override def setupStubs(): Unit = DownstreamStub.onError(
            method = POST,
            uri = downstreamUri,
            errorStatus = status,
            errorBody = downstreamErrorBody(code)
          )

          wireMockServer.resetRequests()
          val response: WSResponse = await(request().post(validBody))

          wireMockServer.verify(1, postRequestedFor(urlEqualTo(downstreamUri)))
          response.status shouldBe INTERNAL_SERVER_ERROR
          response.json shouldBe InternalError.asJson
          response.header("Content-Type") shouldBe Some("application/json")
          response.header("X-CorrelationId").nonEmpty shouldBe true
        }
      }
    }
  }

  private trait Test {
    val nino: String    = "AA123456A"
    val taxYear: String = "2026-27"

    def downstreamUri: String = s"/test-support/cis/deductions/$nino/26-27"

    def setupStubs(): Unit = ()

    def request(): WSRequest = {
      AuthStub.authorised()
      setupStubs()
      buildRequest(s"/deductions/cis/$nino/$taxYear")
        .withHttpHeaders(
          (ACCEPT, "application/vnd.hmrc.1.0+json"),
          (AUTHORIZATION, "Bearer 123"),
          ("X-Client-Id", clientId)
        )
    }

  }

}
